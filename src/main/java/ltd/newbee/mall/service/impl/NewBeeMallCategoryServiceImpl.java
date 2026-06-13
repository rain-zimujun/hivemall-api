/**
 * 严肃声明：
 * 开源版本请务必保留此注释头信息，若删除我方将保留所有法律责任追究！
 * 本软件已申请软件著作权，受国家版权局知识产权以及国家计算机软件著作权保护！
 * 可正常分享和学习源码，不得用于违法犯罪活动，违者必究！
 * Copyright (c) 2019-2021 十三 all rights reserved.
 * 版权所有，侵权必究！
 */
package ltd.newbee.mall.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.json.JSONUtil;
import ltd.newbee.mall.api.mall.vo.NewBeeMallIndexCategoryVO;
import ltd.newbee.mall.api.mall.vo.SecondLevelCategoryVO;
import ltd.newbee.mall.api.mall.vo.ThirdLevelCategoryVO;
import ltd.newbee.mall.common.Constants;
import ltd.newbee.mall.common.NewBeeMallCategoryLevelEnum;
import ltd.newbee.mall.common.RedisConstants;
import ltd.newbee.mall.common.ServiceResultEnum;
import ltd.newbee.mall.dao.GoodsCategoryMapper;
import ltd.newbee.mall.entity.GoodsCategory;
import ltd.newbee.mall.service.NewBeeMallCategoryService;
import ltd.newbee.mall.util.PageQueryUtil;
import ltd.newbee.mall.util.PageResult;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static java.util.stream.Collectors.groupingBy;

@Slf4j
@Service
public class NewBeeMallCategoryServiceImpl implements NewBeeMallCategoryService {

    @Autowired
    private GoodsCategoryMapper goodsCategoryMapper;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Autowired
    private RedissonClient redissonClient;

    /** 缓存重建线程池 */
    private static final ThreadPoolExecutor CACHE_REBUILD_EXECUTOR = new ThreadPoolExecutor(
            2, 4, 60, TimeUnit.SECONDS,
            new LinkedBlockingQueue<>(10),
            new ThreadPoolExecutor.DiscardPolicy()
    );

    // ==================== 读操作 ====================

    @Override
    public List<NewBeeMallIndexCategoryVO> getCategoriesForIndex() {
        // 1. 从 Redis Hash 查预组装树（逻辑过期）
        try {
            Map<Object, Object> cache = stringRedisTemplate.opsForHash().entries(RedisConstants.CATEGORY_TREE_KEY);
            if (!cache.isEmpty()) {
                String dataJson = (String) cache.get("data");
                String expireTimeStr = (String) cache.get("expireTime");
                if (dataJson != null && expireTimeStr != null) {
                    long expireTime = Long.parseLong(expireTimeStr);
                    if (expireTime < System.currentTimeMillis()) {
                        log.debug("cache expired, key={}", RedisConstants.CATEGORY_TREE_KEY);
                        tryRebuildCategoryTree();
                    } else {
                        log.debug("cache hit, key={}", RedisConstants.CATEGORY_TREE_KEY);
                    }
                    return JSONUtil.toList(dataJson, NewBeeMallIndexCategoryVO.class);
                }
            }
            log.debug("cache miss, key={}", RedisConstants.CATEGORY_TREE_KEY);
        } catch (Exception e) {
            log.warn("Redis read异常, 回退DB, key={}", RedisConstants.CATEGORY_TREE_KEY, e);
        }

        // 2. 冷启动（无缓存）→ 同步查 DB + 写缓存
        List<NewBeeMallIndexCategoryVO> result = buildCategoryTree();
        saveCategoryTreeToCache(result != null ? result : Collections.emptyList(), false);
        return result;
    }

    /**
     * 异步重建分类树缓存（逻辑过期时调用）
     */
    private void tryRebuildCategoryTree() {
        RLock lock = redissonClient.getLock(RedisConstants.CATEGORY_TREE_KEY + ":lock");
        try {
            if (lock.tryLock(0, 30, TimeUnit.SECONDS)) {
                CACHE_REBUILD_EXECUTOR.submit(() -> {
                    try {
                        log.debug("cache rebuilding, key={}", RedisConstants.CATEGORY_TREE_KEY);
                        List<NewBeeMallIndexCategoryVO> tree = buildCategoryTree();
                        saveCategoryTreeToCache(tree != null ? tree : Collections.emptyList(), true);
                        log.debug("cache rebuilt, key={}", RedisConstants.CATEGORY_TREE_KEY);
                    } catch (Exception e) {
                        log.error("缓存重建异常, key={}", RedisConstants.CATEGORY_TREE_KEY, e);
                    } finally {
                        lock.unlock();
                    }
                });
            }
        } catch (Exception e) {
            log.warn("获取重建锁异常, key={}", RedisConstants.CATEGORY_TREE_KEY, e);
        }
    }

    @Override
    public PageResult getCategorisPage(PageQueryUtil pageUtil) {
        // 尝试从 Redis 全量列表中过滤 + 分页
        Integer categoryLevel = (Integer) pageUtil.get("categoryLevel");
        Long parentId = (Long) pageUtil.get("parentId");

        if (categoryLevel != null && parentId != null) {
            String key = RedisConstants.CATEGORY_LEVEL_KEY + categoryLevel;
            try {
                String json = stringRedisTemplate.opsForValue().get(key);
                if (json != null) {
                    log.debug("cache hit, key={}", key);
                    List<GoodsCategory> allAtLevel = JSONUtil.toList(json, GoodsCategory.class);
                    // 按 parentId 过滤 + 按 rank 排序
                    List<GoodsCategory> filtered = allAtLevel.stream()
                            .filter(c -> c.getParentId().equals(parentId))
                            .sorted(Comparator.comparing(GoodsCategory::getCategoryRank).reversed())
                            .collect(Collectors.toList());
                    int total = filtered.size();
                    // 手动分页
                    int start = (pageUtil.getPage() - 1) * pageUtil.getLimit();
                    int end = Math.min(start + pageUtil.getLimit(), total);
                    List<GoodsCategory> pageList = start >= total
                            ? Collections.emptyList()
                            : filtered.subList(start, end);
                    return new PageResult(pageList, total, pageUtil.getLimit(), pageUtil.getPage());
                }
                log.debug("cache miss, key={}", key);
            } catch (Exception e) {
                log.warn("Redis read异常, 回退DB, key={}", key, e);
            }
        }

        // 缓存未命中或异常 → 走 DB，顺便预热缓存
        List<GoodsCategory> goodsCategories = goodsCategoryMapper.findGoodsCategoryList(pageUtil);
        int total = goodsCategoryMapper.getTotalGoodsCategories(pageUtil);

        if (categoryLevel != null) {
            warmLevelCache(categoryLevel);
        }

        return new PageResult(goodsCategories, total, pageUtil.getLimit(), pageUtil.getPage());
    }

    @Override
    public List<GoodsCategory> selectByLevelAndParentIdsAndNumber(List<Long> parentIds, int categoryLevel) {
        String key = RedisConstants.CATEGORY_LEVEL_KEY + categoryLevel;
        List<GoodsCategory> allAtLevel = null;

        // 1. 尝试从 Redis 取全量列表
        try {
            String json = stringRedisTemplate.opsForValue().get(key);
            if (json != null) {
                log.debug("cache hit, key={}", key);
                allAtLevel = JSONUtil.toList(json, GoodsCategory.class);
            } else {
                log.debug("cache miss, key={}", key);
            }
        } catch (Exception e) {
            log.warn("Redis read异常, 回退DB, key={}", key, e);
        }

        // 2. 未命中 → 查 DB 并回填缓存
        if (allAtLevel == null) {
            allAtLevel = goodsCategoryMapper.selectByLevel(categoryLevel);
            long ttl = allAtLevel.isEmpty()
                    ? RedisConstants.CATEGORY_CACHE_NULL_TTL_SECONDS
                    : RedisConstants.CATEGORY_CACHE_TTL_SECONDS
                            + ThreadLocalRandom.current().nextLong(0, RedisConstants.CATEGORY_CACHE_TTL_OFFSET_SECONDS);
            try {
                stringRedisTemplate.opsForValue().set(key, JSONUtil.toJsonStr(allAtLevel), Duration.ofSeconds(ttl));
                log.debug("cache set, key={}, ttl={}s", key, ttl);
            } catch (Exception e) {
                log.warn("Redis write异常, 跳过, key={}", key, e);
            }
        }

        // 3. 按 parentIds 过滤
        return allAtLevel.stream()
                .filter(c -> parentIds.contains(c.getParentId()))
                .collect(Collectors.toList());
    }

    // ==================== 写操作（延迟双删） ====================

    @Override
    public String saveCategory(GoodsCategory goodsCategory) {
        GoodsCategory temp = goodsCategoryMapper.selectByLevelAndName(goodsCategory.getCategoryLevel(), goodsCategory.getCategoryName());
        if (temp != null) {
            return ServiceResultEnum.SAME_CATEGORY_EXIST.getResult();
        }
        if (goodsCategoryMapper.insertSelective(goodsCategory) > 0) {
            delayDoubleDelete(goodsCategory.getCategoryLevel());
            return ServiceResultEnum.SUCCESS.getResult();
        }
        return ServiceResultEnum.DB_ERROR.getResult();
    }

    @Override
    public String updateGoodsCategory(GoodsCategory goodsCategory) {
        GoodsCategory temp = goodsCategoryMapper.selectByPrimaryKey(goodsCategory.getCategoryId());
        if (temp == null) {
            return ServiceResultEnum.DATA_NOT_EXIST.getResult();
        }
        GoodsCategory temp2 = goodsCategoryMapper.selectByLevelAndName(goodsCategory.getCategoryLevel(), goodsCategory.getCategoryName());
        if (temp2 != null && !temp2.getCategoryId().equals(goodsCategory.getCategoryId())) {
            //同名且不同id 不能继续修改
            return ServiceResultEnum.SAME_CATEGORY_EXIST.getResult();
        }
        if (goodsCategoryMapper.updateByPrimaryKeySelective(goodsCategory) > 0) {
            delayDoubleDelete(goodsCategory.getCategoryLevel());
            return ServiceResultEnum.SUCCESS.getResult();
        }
        return ServiceResultEnum.DB_ERROR.getResult();
    }

    @Override
    public Boolean deleteBatch(Long[] ids) {
        if (ids.length < 1) {
            return false;
        }
        boolean success = goodsCategoryMapper.deleteBatch(ids) > 0;
        if (success) {
            // 批量删除可能跨级别，删除全部分类缓存 key
            delayDoubleDeleteAll();
        }
        return success;
    }

    // ==================== 私有方法 ====================

    /**
     * 构建三级分类树（原有 DB 组装逻辑，提取为独立方法）
     */
    private List<NewBeeMallIndexCategoryVO> buildCategoryTree() {
        List<NewBeeMallIndexCategoryVO> newBeeMallIndexCategoryVOS = new ArrayList<>();
        //获取一级分类的固定数量的数据
        List<GoodsCategory> firstLevelCategories = goodsCategoryMapper.selectByLevelAndParentIdsAndNumber(
                Collections.singletonList(0L), NewBeeMallCategoryLevelEnum.LEVEL_ONE.getLevel(), Constants.INDEX_CATEGORY_NUMBER);
        if (!CollectionUtils.isEmpty(firstLevelCategories)) {
            List<Long> firstLevelCategoryIds = firstLevelCategories.stream().map(GoodsCategory::getCategoryId).collect(Collectors.toList());
            //获取二级分类的数据
            List<GoodsCategory> secondLevelCategories = goodsCategoryMapper.selectByLevelAndParentIdsAndNumber(
                    firstLevelCategoryIds, NewBeeMallCategoryLevelEnum.LEVEL_TWO.getLevel(), 0);
            if (!CollectionUtils.isEmpty(secondLevelCategories)) {
                List<Long> secondLevelCategoryIds = secondLevelCategories.stream().map(GoodsCategory::getCategoryId).collect(Collectors.toList());
                //获取三级分类的数据
                List<GoodsCategory> thirdLevelCategories = goodsCategoryMapper.selectByLevelAndParentIdsAndNumber(
                        secondLevelCategoryIds, NewBeeMallCategoryLevelEnum.LEVEL_THREE.getLevel(), 0);
                if (!CollectionUtils.isEmpty(thirdLevelCategories)) {
                    //根据 parentId 将 thirdLevelCategories 分组
                    Map<Long, List<GoodsCategory>> thirdLevelCategoryMap = thirdLevelCategories.stream().collect(groupingBy(GoodsCategory::getParentId));
                    List<SecondLevelCategoryVO> secondLevelCategoryVOS = new ArrayList<>();
                    //处理二级分类
                    for (GoodsCategory secondLevelCategory : secondLevelCategories) {
                        SecondLevelCategoryVO secondLevelCategoryVO = new SecondLevelCategoryVO();
                        BeanUtil.copyProperties(secondLevelCategory, secondLevelCategoryVO);
                        //如果该二级分类下有数据则放入 secondLevelCategoryVOS 对象中
                        if (thirdLevelCategoryMap.containsKey(secondLevelCategory.getCategoryId())) {
                            //根据二级分类的id取出thirdLevelCategoryMap分组中的三级分类list
                            List<GoodsCategory> tempGoodsCategories = thirdLevelCategoryMap.get(secondLevelCategory.getCategoryId());
                            secondLevelCategoryVO.setThirdLevelCategoryVOS((BeanUtil.copyToList(tempGoodsCategories, ThirdLevelCategoryVO.class)));
                            secondLevelCategoryVOS.add(secondLevelCategoryVO);
                        }
                    }
                    //处理一级分类
                    if (!CollectionUtils.isEmpty(secondLevelCategoryVOS)) {
                        //根据 parentId 将 thirdLevelCategories 分组
                        Map<Long, List<SecondLevelCategoryVO>> secondLevelCategoryVOMap = secondLevelCategoryVOS.stream().collect(groupingBy(SecondLevelCategoryVO::getParentId));
                        for (GoodsCategory firstCategory : firstLevelCategories) {
                            NewBeeMallIndexCategoryVO newBeeMallIndexCategoryVO = new NewBeeMallIndexCategoryVO();
                            BeanUtil.copyProperties(firstCategory, newBeeMallIndexCategoryVO);
                            //如果该一级分类下有数据则放入 newBeeMallIndexCategoryVOS 对象中
                            if (secondLevelCategoryVOMap.containsKey(firstCategory.getCategoryId())) {
                                //根据一级分类的id取出secondLevelCategoryVOMap分组中的二级级分类list
                                List<SecondLevelCategoryVO> tempGoodsCategories = secondLevelCategoryVOMap.get(firstCategory.getCategoryId());
                                newBeeMallIndexCategoryVO.setSecondLevelCategoryVOS(tempGoodsCategories);
                                newBeeMallIndexCategoryVOS.add(newBeeMallIndexCategoryVO);
                            }
                        }
                    }
                }
            }
            return newBeeMallIndexCategoryVOS;
        } else {
            return null;
        }
    }

    /**
     * 预组装树写入 Redis Hash（含逻辑过期时间）
     */
    private void saveCategoryTreeToCache(List<NewBeeMallIndexCategoryVO> tree, boolean isRebuild) {
        String key = RedisConstants.CATEGORY_TREE_KEY;
        long ttlSeconds = tree.isEmpty()
                ? RedisConstants.CATEGORY_CACHE_NULL_TTL_SECONDS
                : RedisConstants.CATEGORY_CACHE_TTL_SECONDS
                        + ThreadLocalRandom.current().nextLong(0, RedisConstants.CATEGORY_CACHE_TTL_OFFSET_SECONDS);
        long physicalTtlSeconds = ttlSeconds + 300; // 物理 TTL 比逻辑多 5min 兜底
        Map<String, String> hash = new HashMap<>();
        hash.put("data", JSONUtil.toJsonStr(tree));
        hash.put("expireTime", String.valueOf(System.currentTimeMillis() + ttlSeconds * 1000));
        try {
            stringRedisTemplate.opsForHash().putAll(key, hash);
            if (!isRebuild) {
                stringRedisTemplate.expire(key, Duration.ofSeconds(physicalTtlSeconds));
            }
            log.debug("cache saved, key={}, logicalTtl={}s, physicalTtl={}s, rebuild={}",
                    key, ttlSeconds, physicalTtlSeconds, isRebuild);
        } catch (Exception e) {
            log.warn("Redis write异常, 跳过, key={}", key, e);
        }
    }

    /**
     * 预热指定级别的分类缓存
     */
    private void warmLevelCache(int categoryLevel) {
        String key = RedisConstants.CATEGORY_LEVEL_KEY + categoryLevel;
        try {
            // 已有缓存则跳过
            if (Boolean.TRUE.equals(stringRedisTemplate.hasKey(key))) {
                return;
            }
            List<GoodsCategory> all = goodsCategoryMapper.selectByLevel(categoryLevel);
            long ttl = all.isEmpty()
                    ? RedisConstants.CATEGORY_CACHE_NULL_TTL_SECONDS
                    : RedisConstants.CATEGORY_CACHE_TTL_SECONDS
                            + ThreadLocalRandom.current().nextLong(0, RedisConstants.CATEGORY_CACHE_TTL_OFFSET_SECONDS);
            stringRedisTemplate.opsForValue().set(key, JSONUtil.toJsonStr(all), Duration.ofSeconds(ttl));
            log.debug("cache warmed, key={}, ttl={}s", key, ttl);
        } catch (Exception e) {
            log.warn("Redis write异常, 跳过缓存预热, key={}", key, e);
        }
    }

    /**
     * 延迟双删 — 指定级别
     */
    private void delayDoubleDelete(int categoryLevel) {
        String levelKey = RedisConstants.CATEGORY_LEVEL_KEY + categoryLevel;
        String treeKey = RedisConstants.CATEGORY_TREE_KEY;
        // 第 1 次删除
        try {
            stringRedisTemplate.delete(levelKey);
            stringRedisTemplate.delete(treeKey);
            log.debug("cache deleted (1st), key={}, {}", levelKey, treeKey);
        } catch (Exception e) {
            log.warn("Redis delete异常(1st), key={}", levelKey, e);
        }
        // 更新 DB（调用方已执行，此处 sleep 等待并发读）
        try {
            Thread.sleep(500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        // 第 2 次删除（finally 兜底）
        finally {
            try {
                stringRedisTemplate.delete(levelKey);
                stringRedisTemplate.delete(treeKey);
                log.debug("cache deleted (2nd), key={}, {}", levelKey, treeKey);
            } catch (Exception e) {
                log.warn("Redis delete异常(2nd), key={}", levelKey, e);
            }
        }
    }

    /**
     * 延迟双删 — 全部分类 key（用于批量删除）
     */
    private void delayDoubleDeleteAll() {
        String key1 = RedisConstants.CATEGORY_LEVEL_KEY + 1;
        String key2 = RedisConstants.CATEGORY_LEVEL_KEY + 2;
        String key3 = RedisConstants.CATEGORY_LEVEL_KEY + 3;
        String treeKey = RedisConstants.CATEGORY_TREE_KEY;
        // 第 1 次删除
        try {
            stringRedisTemplate.delete(List.of(key1, key2, key3, treeKey));
            log.debug("cache deleted (1st), keys={},{},{},{}", key1, key2, key3, treeKey);
        } catch (Exception e) {
            log.warn("Redis delete异常(1st)", e);
        }
        try {
            Thread.sleep(500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        // 第 2 次删除（finally 兜底）
        finally {
            try {
                stringRedisTemplate.delete(List.of(key1, key2, key3, treeKey));
                log.debug("cache deleted (2nd), keys={},{},{},{}", key1, key2, key3, treeKey);
            } catch (Exception e) {
                log.warn("Redis delete异常(2nd)", e);
            }
        }
    }

    @Override
    public GoodsCategory getGoodsCategoryById(Long id) {
        return goodsCategoryMapper.selectByPrimaryKey(id);
    }
}
