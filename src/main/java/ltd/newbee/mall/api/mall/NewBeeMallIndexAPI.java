/**
 * 严肃声明：
 * 开源版本请务必保留此注释头信息，若删除我方将保留所有法律责任追究！
 * 本软件已申请软件著作权，受国家版权局知识产权以及国家计算机软件著作权保护！
 * 可正常分享和学习源码，不得用于违法犯罪活动，违者必究！
 * Copyright (c) 2019-2021 十三 all rights reserved.
 * 版权所有，侵权必究！
 */
package ltd.newbee.mall.api.mall;

import cn.hutool.json.JSONUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import ltd.newbee.mall.api.mall.vo.IndexInfoVO;
import ltd.newbee.mall.api.mall.vo.NewBeeMallIndexCarouselVO;
import ltd.newbee.mall.api.mall.vo.NewBeeMallIndexConfigGoodsVO;
import ltd.newbee.mall.common.Constants;
import ltd.newbee.mall.common.IndexConfigTypeEnum;
import ltd.newbee.mall.common.RedisConstants;
import ltd.newbee.mall.service.NewBeeMallCarouselService;
import ltd.newbee.mall.service.NewBeeMallIndexConfigService;
import ltd.newbee.mall.util.Result;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

@RestController
@Tag(name = "1.新蜂商城首页接口")
@RequestMapping("/api/v1")
@Slf4j
public class NewBeeMallIndexAPI {

    @Resource
    private NewBeeMallCarouselService newBeeMallCarouselService;

    @Resource
    private NewBeeMallIndexConfigService newBeeMallIndexConfigService;

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Resource
    private RedissonClient redissonClient;

    /** 缓存重建线程池 */
    private static final ThreadPoolExecutor CACHE_REBUILD_EXECUTOR = new ThreadPoolExecutor(
            2, 4, 60, TimeUnit.SECONDS,
            new LinkedBlockingQueue<>(10),
            new ThreadPoolExecutor.DiscardPolicy()
    );

    @GetMapping("/index-infos")
    @Operation(summary = "获取首页数据", description = "轮播图、新品、推荐等")
    public Result<IndexInfoVO> indexInfo() {
        // 1. 查 Redis Hash
        try {
            Map<Object, Object> cache = stringRedisTemplate.opsForHash().entries(RedisConstants.INDEX_INFO_KEY);
            if (!cache.isEmpty()) {
                String dataJson = (String) cache.get("data");
                String expireTimeStr = (String) cache.get("expireTime");
                if (dataJson != null && expireTimeStr != null) {
                    long expireTime = Long.parseLong(expireTimeStr);
                    // 逻辑过期 → 异步重建，返回旧数据
                    if (expireTime < System.currentTimeMillis()) {
                        log.debug("cache expired, key={}", RedisConstants.INDEX_INFO_KEY);
                        tryRebuildIndexCache();
                    } else {
                        log.debug("cache hit, key={}", RedisConstants.INDEX_INFO_KEY);
                    }
                    return Result.ok(JSONUtil.toBean(dataJson, IndexInfoVO.class));
                }
            }
            log.debug("cache miss, key={}", RedisConstants.INDEX_INFO_KEY);
        } catch (Exception e) {
            log.warn("Redis 读取首页缓存异常, 回退 DB, key={}", RedisConstants.INDEX_INFO_KEY, e);
        }

        // 2. 冷启动（无缓存）→ 同步查 DB + 写缓存
        IndexInfoVO indexInfoVO = loadIndexInfoFromDB();
        saveIndexInfoToCache(indexInfoVO, false);
        return Result.ok(indexInfoVO);
    }

    /**
     * 异步重建缓存（逻辑过期时调用）
     */
    private void tryRebuildIndexCache() {
        RLock lock = redissonClient.getLock(RedisConstants.INDEX_INFO_KEY + ":lock");
        // 非阻塞 tryLock，拿不到说明别的线程已在重建
        try {
            if (lock.tryLock(0, 30, TimeUnit.SECONDS)) {
                CACHE_REBUILD_EXECUTOR.submit(() -> {
                    try {
                        log.debug("cache rebuilding, key={}", RedisConstants.INDEX_INFO_KEY);
                        IndexInfoVO indexInfoVO = loadIndexInfoFromDB();
                        saveIndexInfoToCache(indexInfoVO, true);
                        log.debug("cache rebuilt, key={}", RedisConstants.INDEX_INFO_KEY);
                    } catch (Exception e) {
                        log.error("缓存重建异常, key={}", RedisConstants.INDEX_INFO_KEY, e);
                    } finally {
                        lock.unlock();
                    }
                });
            }
        } catch (Exception e) {
            log.warn("获取重建锁异常, key={}", RedisConstants.INDEX_INFO_KEY, e);
        }
    }

    /**
     * 从 DB 查询首页数据
     */
    private IndexInfoVO loadIndexInfoFromDB() {
        IndexInfoVO indexInfoVO = new IndexInfoVO();
        List<NewBeeMallIndexCarouselVO> carousels = newBeeMallCarouselService.getCarouselsForIndex(Constants.INDEX_CAROUSEL_NUMBER);
        List<NewBeeMallIndexConfigGoodsVO> hotGoodses = newBeeMallIndexConfigService.getConfigGoodsesForIndex(
                IndexConfigTypeEnum.INDEX_GOODS_HOT.getType(), Constants.INDEX_GOODS_HOT_NUMBER);
        List<NewBeeMallIndexConfigGoodsVO> newGoodses = newBeeMallIndexConfigService.getConfigGoodsesForIndex(
                IndexConfigTypeEnum.INDEX_GOODS_NEW.getType(), Constants.INDEX_GOODS_NEW_NUMBER);
        List<NewBeeMallIndexConfigGoodsVO> recommendGoodses = newBeeMallIndexConfigService.getConfigGoodsesForIndex(
                IndexConfigTypeEnum.INDEX_GOODS_RECOMMOND.getType(), Constants.INDEX_GOODS_RECOMMOND_NUMBER);
        indexInfoVO.setCarousels(carousels);
        indexInfoVO.setHotGoodses(hotGoodses);
        indexInfoVO.setNewGoodses(newGoodses);
        indexInfoVO.setRecommendGoodses(recommendGoodses);
        return indexInfoVO;
    }

    /**
     * 首页数据写入 Redis Hash（含逻辑过期时间）
     */
    private void saveIndexInfoToCache(IndexInfoVO indexInfoVO, boolean isRebuild) {
        boolean isEmpty = indexInfoVO.getCarousels() == null || indexInfoVO.getCarousels().isEmpty();
        long ttlSeconds = isEmpty
                ? RedisConstants.INDEX_INFO_NULL_TTL_SECONDS
                : RedisConstants.INDEX_INFO_TTL_SECONDS
                        + ThreadLocalRandom.current().nextLong(0, RedisConstants.INDEX_INFO_TTL_OFFSET_SECONDS);
        long physicalTtlSeconds = ttlSeconds + 300; // 物理 TTL 比逻辑多 5min 兜底
        Map<String, String> hash = new HashMap<>();
        hash.put("data", JSONUtil.toJsonStr(indexInfoVO));
        hash.put("expireTime", String.valueOf(System.currentTimeMillis() + ttlSeconds * 1000));
        try {
            stringRedisTemplate.opsForHash().putAll(RedisConstants.INDEX_INFO_KEY, hash);
            if (!isRebuild) {
                stringRedisTemplate.expire(RedisConstants.INDEX_INFO_KEY, java.time.Duration.ofSeconds(physicalTtlSeconds));
            }
            log.debug("cache saved, key={}, logicalTtl={}s, physicalTtl={}s, rebuild={}",
                    RedisConstants.INDEX_INFO_KEY, ttlSeconds, physicalTtlSeconds, isRebuild);
        } catch (Exception e) {
            log.warn("Redis 写入首页缓存异常, key={}", RedisConstants.INDEX_INFO_KEY, e);
        }
    }
}
