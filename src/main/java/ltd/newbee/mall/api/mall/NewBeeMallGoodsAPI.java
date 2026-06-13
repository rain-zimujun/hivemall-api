/**
 * 严肃声明：
 * 开源版本请务必保留此注释头信息，若删除我方将保留所有法律责任追究！
 * 本系统已申请软件著作权，受国家版权局知识产权以及国家计算机软件著作权保护！
 * 可正常分享和学习源码，不得用于违法犯罪活动，违者必究！
 * Copyright (c) 2019-2021 十三 all rights reserved.
 * 版权所有，侵权必究！
 */
package ltd.newbee.mall.api.mall;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.json.JSONUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import ltd.newbee.mall.api.mall.vo.NewBeeMallGoodsDetailVO;
import ltd.newbee.mall.api.mall.vo.NewBeeMallSearchGoodsVO;
import ltd.newbee.mall.common.Constants;
import ltd.newbee.mall.common.NewBeeMallException;
import ltd.newbee.mall.common.ServiceResultEnum;
import ltd.newbee.mall.config.annotation.TokenToMallUser;
import ltd.newbee.mall.entity.MallUser;
import ltd.newbee.mall.entity.NewBeeMallGoods;
import ltd.newbee.mall.service.NewBeeMallGoodsService;
import ltd.newbee.mall.util.PageQueryUtil;
import ltd.newbee.mall.util.PageResult;
import ltd.newbee.mall.util.Result;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

@Slf4j
@RestController
@Tag(name = "4.新蜂商城商品相关接口")
@RequestMapping("/api/v1")
public class NewBeeMallGoodsAPI {

    @Resource
    private NewBeeMallGoodsService newBeeMallGoodsService;

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Resource
    private RedissonClient redissonClient;

    private static final String GOODS_DETAIL_KEY_PREFIX = "goods:detail:";

    private static final ThreadPoolExecutor CACHE_REBUILD_EXECUTOR = new ThreadPoolExecutor(
            2, 4, 60, TimeUnit.SECONDS,
            new LinkedBlockingQueue<>(10),
            new ThreadPoolExecutor.DiscardPolicy()
    );

    private static final long GOODS_DETAIL_CACHE_TTL_MS = 1800 * 1000;
    private static final long GOODS_DETAIL_NULL_TTL_MS = 300 * 1000;
    private static final long GOODS_DETAIL_TTL_OFFSET_MS = 600 * 1000;

    @GetMapping("/search")
    @Operation(summary = "商品搜索接口", description = "根据关键字和分类id进行搜索")
    public Result<PageResult<List<NewBeeMallSearchGoodsVO>>> search(@RequestParam(required = false) String keyword,
                                                                    @RequestParam(required = false) Long goodsCategoryId,
                                                                    @RequestParam(required = false) String orderBy,
                                                                    @RequestParam(required = false) Integer pageNumber,
                                                                    @TokenToMallUser MallUser loginMallUser) {

        log.info("goods search api,keyword={},goodsCategoryId={},orderBy={},pageNumber={},userId={}", keyword, goodsCategoryId, orderBy, pageNumber, loginMallUser.getUserId());

        Map params = new HashMap(8);
        if (goodsCategoryId == null && !StringUtils.hasText(keyword)) {
            NewBeeMallException.fail("非法的搜索参数");
        }
        if (pageNumber == null || pageNumber < 1) {
            pageNumber = 1;
        }
        params.put("goodsCategoryId", goodsCategoryId);
        params.put("page", pageNumber);
        params.put("limit", Constants.GOODS_SEARCH_PAGE_LIMIT);
        if (StringUtils.hasText(keyword)) {
            params.put("keyword", keyword.trim());
        }
        if (StringUtils.hasText(orderBy)) {
            params.put("orderBy", orderBy.trim());
        }
        params.put("goodsSellStatus", Constants.SELL_STATUS_UP);
        PageQueryUtil pageUtil = new PageQueryUtil(params);
        return Result.ok(newBeeMallGoodsService.searchNewBeeMallGoods(pageUtil));
    }

    @GetMapping("/goods/detail/{goodsId}")
    @Operation(summary = "商品详情接口", description = "传参为商品id")
    public Result<NewBeeMallGoodsDetailVO> goodsDetail(@PathVariable("goodsId") Long goodsId, @TokenToMallUser MallUser loginMallUser) {
        log.info("goods detail api,goodsId={},userId={}", goodsId, loginMallUser.getUserId());
        if (goodsId < 1) {
            return Result.fail("参数异常");
        }

        String cacheKey = GOODS_DETAIL_KEY_PREFIX + goodsId;

        try {
            Map<Object, Object> cache = stringRedisTemplate.opsForHash().entries(cacheKey);
            if (!cache.isEmpty()) {
                String dataJson = (String) cache.get("data");
                String expireTimeStr = (String) cache.get("expireTime");
                if (dataJson != null && expireTimeStr != null) {
                    if ("null".equals(dataJson)) {
                        log.debug("cache hit (null), key={}", cacheKey);
                        return Result.fail(ServiceResultEnum.GOODS_PUT_DOWN.getResult());
                    }
                    long expireTime = Long.parseLong(expireTimeStr);
                    if (expireTime < System.currentTimeMillis()) {
                        log.debug("cache expired, key={}", cacheKey);
                        tryRebuildGoodsDetail(cacheKey, goodsId);
                    } else {
                        log.debug("cache hit, key={}", cacheKey);
                    }
                    return Result.ok(JSONUtil.toBean(dataJson, NewBeeMallGoodsDetailVO.class));
                }
            }
            log.debug("cache miss, key={}", cacheKey);
        } catch (Exception e) {
            log.warn("Redis 读取商品详情缓存异常, key={}", cacheKey, e);
        }

        NewBeeMallGoods goods;
        try {
            goods = newBeeMallGoodsService.getNewBeeMallGoodsById(goodsId);
        } catch (NewBeeMallException e) {
            if (!ServiceResultEnum.GOODS_PUT_DOWN.getResult().equals(e.getMessage())) {
                saveNullGoodsDetailToCache(cacheKey);
            }
            throw e;
        }
        if (Constants.SELL_STATUS_UP != goods.getGoodsSellStatus()) {
            saveNullGoodsDetailToCache(cacheKey);
            NewBeeMallException.fail(ServiceResultEnum.GOODS_PUT_DOWN.getResult());
        }
        NewBeeMallGoodsDetailVO goodsDetailVO = new NewBeeMallGoodsDetailVO();
        BeanUtil.copyProperties(goods, goodsDetailVO);
        goodsDetailVO.setGoodsCarouselList(goods.getGoodsCarousel().split(","));

        saveGoodsDetailToCache(cacheKey, goodsDetailVO, false);
        return Result.ok(goodsDetailVO);
    }

    private void tryRebuildGoodsDetail(String cacheKey, Long goodsId) {
        RLock lock = redissonClient.getLock(cacheKey + ":lock");
        try {
            if (lock.tryLock(0, 30, TimeUnit.SECONDS)) {
                CACHE_REBUILD_EXECUTOR.submit(() -> {
                    try {
                        log.debug("cache rebuilding, key={}", cacheKey);
                        NewBeeMallGoods goods = newBeeMallGoodsService.getNewBeeMallGoodsById(goodsId);
                        if (Constants.SELL_STATUS_UP == goods.getGoodsSellStatus()) {
                            NewBeeMallGoodsDetailVO vo = new NewBeeMallGoodsDetailVO();
                            BeanUtil.copyProperties(goods, vo);
                            vo.setGoodsCarouselList(goods.getGoodsCarousel().split(","));
                            saveGoodsDetailToCache(cacheKey, vo, true);
                        } else {
                            saveNullGoodsDetailToCache(cacheKey);
                        }
                        log.debug("cache rebuilt, key={}", cacheKey);
                    } catch (NewBeeMallException e) {
                        if (!ServiceResultEnum.GOODS_PUT_DOWN.getResult().equals(e.getMessage())) {
                            saveNullGoodsDetailToCache(cacheKey);
                        }
                    } catch (Exception e) {
                        log.error("缓存重建异常, key={}", cacheKey, e);
                    } finally {
                        lock.unlock();
                    }
                });
            }
        } catch (Exception e) {
            log.warn("获取重建锁异常, key={}", cacheKey, e);
        }
    }

    private void saveGoodsDetailToCache(String key, NewBeeMallGoodsDetailVO vo, boolean isRebuild) {
        long ttlMs = GOODS_DETAIL_CACHE_TTL_MS + ThreadLocalRandom.current().nextLong(0, GOODS_DETAIL_TTL_OFFSET_MS);
        long physicalTtlMs = ttlMs + 300_000;
        Map<String, String> hash = new HashMap<>();
        hash.put("data", JSONUtil.toJsonStr(vo));
        hash.put("expireTime", String.valueOf(System.currentTimeMillis() + ttlMs));
        try {
            stringRedisTemplate.opsForHash().putAll(key, hash);
            if (!isRebuild) {
                stringRedisTemplate.expire(key, Duration.ofMillis(physicalTtlMs));
            }
            log.debug("cache saved, key={}, logicalTtl={}ms, physicalTtl={}ms, rebuild={}", key, ttlMs, physicalTtlMs, isRebuild);
        } catch (Exception e) {
            log.warn("Redis 写入商品详情缓存异常, key={}", key, e);
        }
    }

    private void saveNullGoodsDetailToCache(String key) {
        Map<String, String> hash = new HashMap<>();
        hash.put("data", "null");
        hash.put("expireTime", String.valueOf(System.currentTimeMillis() + GOODS_DETAIL_NULL_TTL_MS));
        try {
            stringRedisTemplate.opsForHash().putAll(key, hash);
            stringRedisTemplate.expire(key, Duration.ofMillis(GOODS_DETAIL_NULL_TTL_MS));
            log.debug("cache saved (null), key={}", key);
        } catch (Exception e) {
            log.warn("Redis 写入商品详情空值缓存异常, key={}", key, e);
        }
    }
}
