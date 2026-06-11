/**
 * 严肃声明：
 * 开源版本请务必保留此注释头信息，若删除我方将保留所有法律责任追究！
 * 本软件已申请软件著作权，受国家版权局知识产权以及国家计算机软件著作权保护！
 * 可正常分享和学习源码，不得用于违法犯罪活动，违者必究！
 * Copyright (c) 2019-2021 十三 all rights reserved.
 * 版权所有，侵权必究！
 */
package ltd.newbee.mall.api.mall;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import ltd.newbee.mall.common.Constants;
import ltd.newbee.mall.common.IndexConfigTypeEnum;
import ltd.newbee.mall.api.mall.vo.IndexInfoVO;
import ltd.newbee.mall.api.mall.vo.NewBeeMallIndexCarouselVO;
import ltd.newbee.mall.api.mall.vo.NewBeeMallIndexConfigGoodsVO;
import ltd.newbee.mall.service.NewBeeMallCarouselService;
import ltd.newbee.mall.service.NewBeeMallIndexConfigService;
import ltd.newbee.mall.util.Result;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cn.hutool.json.JSONUtil;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import ltd.newbee.mall.common.RedisConstants;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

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

    @GetMapping("/index-infos")
    @Operation(summary = "获取首页数据", description = "轮播图、新品、推荐等")
    public Result<IndexInfoVO> indexInfo() {
        // 1. 查 Redis 缓存
        try {
            String json = stringRedisTemplate.opsForValue().get(RedisConstants.INDEX_INFO_KEY);
            if (json != null) {
                log.debug("cache hit, key={}", RedisConstants.INDEX_INFO_KEY);
                return Result.ok(JSONUtil.toBean(json, IndexInfoVO.class));
            }
            log.debug("cache miss, key={}", RedisConstants.INDEX_INFO_KEY);
        } catch (Exception e) {
            log.warn("Redis 读取首页缓存异常, 回退 DB, key={}", RedisConstants.INDEX_INFO_KEY, e);
        }

        // 2. 未命中 → 4 次 DB 查询 + 组装
        IndexInfoVO indexInfoVO = new IndexInfoVO();
        List<NewBeeMallIndexCarouselVO> carousels = newBeeMallCarouselService.getCarouselsForIndex(Constants.INDEX_CAROUSEL_NUMBER);
        List<NewBeeMallIndexConfigGoodsVO> hotGoodses = newBeeMallIndexConfigService.getConfigGoodsesForIndex(IndexConfigTypeEnum.INDEX_GOODS_HOT.getType(), Constants.INDEX_GOODS_HOT_NUMBER);
        List<NewBeeMallIndexConfigGoodsVO> newGoodses = newBeeMallIndexConfigService.getConfigGoodsesForIndex(IndexConfigTypeEnum.INDEX_GOODS_NEW.getType(), Constants.INDEX_GOODS_NEW_NUMBER);
        List<NewBeeMallIndexConfigGoodsVO> recommendGoodses = newBeeMallIndexConfigService.getConfigGoodsesForIndex(IndexConfigTypeEnum.INDEX_GOODS_RECOMMOND.getType(), Constants.INDEX_GOODS_RECOMMOND_NUMBER);
        indexInfoVO.setCarousels(carousels);
        indexInfoVO.setHotGoodses(hotGoodses);
        indexInfoVO.setNewGoodses(newGoodses);
        indexInfoVO.setRecommendGoodses(recommendGoodses);

        // 3. 写入缓存（空值也缓存，防穿透）
        cacheIndexInfo(indexInfoVO);

        return Result.ok(indexInfoVO);
    }

    /**
     * 首页数据写入 Redis 缓存
     */
    private void cacheIndexInfo(IndexInfoVO indexInfoVO) {
        boolean isEmpty = indexInfoVO.getCarousels() == null || indexInfoVO.getCarousels().isEmpty();
        long ttl = isEmpty
                ? RedisConstants.INDEX_INFO_NULL_TTL_SECONDS
                : RedisConstants.INDEX_INFO_TTL_SECONDS
                        + ThreadLocalRandom.current().nextLong(0, RedisConstants.INDEX_INFO_TTL_OFFSET_SECONDS);
        try {
            stringRedisTemplate.opsForValue().set(
                    RedisConstants.INDEX_INFO_KEY,
                    JSONUtil.toJsonStr(indexInfoVO),
                    Duration.ofSeconds(ttl));
            log.debug("cache set, key={}, ttl={}s", RedisConstants.INDEX_INFO_KEY, ttl);
        } catch (Exception e) {
            log.warn("Redis 写入首页缓存异常, 跳过, key={}", RedisConstants.INDEX_INFO_KEY, e);
        }
    }
}
