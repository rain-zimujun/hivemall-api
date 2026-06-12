package ltd.newbee.mall.core;

import cn.hutool.core.bean.BeanUtil;
import ltd.newbee.mall.api.mall.vo.NewBeeMallShoppingCartItemVO;
import ltd.newbee.mall.common.RedisConstants;
import ltd.newbee.mall.dao.NewBeeMallGoodsMapper;
import ltd.newbee.mall.dao.NewBeeMallOrderAddressMapper;
import ltd.newbee.mall.dao.NewBeeMallOrderItemMapper;
import ltd.newbee.mall.dao.NewBeeMallOrderMapper;
import ltd.newbee.mall.dao.NewBeeMallShoppingCartItemMapper;
import ltd.newbee.mall.entity.MallUser;
import ltd.newbee.mall.entity.MallUserAddress;
import ltd.newbee.mall.entity.NewBeeMallOrder;
import ltd.newbee.mall.entity.NewBeeMallOrderAddress;
import ltd.newbee.mall.entity.NewBeeMallOrderItem;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * 订单异步落库处理器
 * <p>
 * 同步完成 Redis 扣库存后，异步将订单数据写入 DB。
 * 失败时自动回补 Redis 库存，防止"库存扣了但订单没生成"。
 * （后续可替换为 RabbitMQ 消费者）
 */
@Slf4j
@Component
public class OrderAsyncProcessor implements InitializingBean {

    /** 异步落库线程池 */
    private static final ThreadPoolExecutor ORDER_EXECUTOR = new ThreadPoolExecutor(
            2, 4, 60, TimeUnit.SECONDS,
            new LinkedBlockingQueue<>(200),
            new ThreadPoolExecutor.DiscardPolicy()
    );

    @Autowired
    private NewBeeMallShoppingCartItemMapper shoppingCartItemMapper;

    @Autowired
    private NewBeeMallOrderMapper orderMapper;

    @Autowired
    private NewBeeMallOrderAddressMapper orderAddressMapper;

    @Autowired
    private NewBeeMallOrderItemMapper orderItemMapper;

    @Autowired
    private NewBeeMallGoodsMapper goodsMapper;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    /** 库存扣减 Lua 脚本 */
    private DefaultRedisScript<Long> stockDecrementScript;

    /** 库存回补 Lua 脚本 */
    private DefaultRedisScript<Long> stockIncrementScript;

    @Override
    public void afterPropertiesSet() {
        stockDecrementScript = new DefaultRedisScript<>();
        stockDecrementScript.setLocation(new ClassPathResource("lua/stock_decrement.lua"));
        stockDecrementScript.setResultType(Long.class);

        stockIncrementScript = new DefaultRedisScript<>();
        stockIncrementScript.setLocation(new ClassPathResource("lua/stock_increment.lua"));
        stockIncrementScript.setResultType(Long.class);
    }

    /**
     * 提交异步落库任务
     */
    public void submitOrder(String orderNo, MallUser loginMallUser, MallUserAddress address,
                            List<NewBeeMallShoppingCartItemVO> items, BigDecimal priceTotal) {
        ORDER_EXECUTOR.submit(() -> {
            try {
                processOrder(orderNo, loginMallUser, address, items, priceTotal);
            } catch (Exception e) {
                log.error("异步落库失败, orderNo={}, 开始回补库存", orderNo, e);
                restoreStock(items);
            }
        });
    }

    /**
     * 异步落库核心逻辑
     */
    private void processOrder(String orderNo, MallUser loginMallUser, MallUserAddress address,
                              List<NewBeeMallShoppingCartItemVO> items, BigDecimal priceTotal) {
        // 1. 删除购物车记录
        List<Long> itemIdList = items.stream()
                .map(NewBeeMallShoppingCartItemVO::getCartItemId)
                .collect(java.util.stream.Collectors.toList());
        if (!itemIdList.isEmpty()) {
            shoppingCartItemMapper.deleteBatch(itemIdList);
        }

        // 2. 插入订单
        NewBeeMallOrder newBeeMallOrder = new NewBeeMallOrder();
        newBeeMallOrder.setOrderNo(orderNo);
        newBeeMallOrder.setUserId(loginMallUser.getUserId());
        newBeeMallOrder.setTotalPrice(priceTotal);
        newBeeMallOrder.setExtraInfo("");
        if (orderMapper.insertSelective(newBeeMallOrder) <= 0) {
            throw new RuntimeException("订单插入失败");
        }

        // 3. 插入订单地址快照
        NewBeeMallOrderAddress orderAddress = new NewBeeMallOrderAddress();
        BeanUtil.copyProperties(address, orderAddress);
        orderAddress.setOrderId(newBeeMallOrder.getOrderId());
        if (orderAddressMapper.insertSelective(orderAddress) <= 0) {
            throw new RuntimeException("订单地址插入失败");
        }

        // 4. 插入订单项快照
        List<NewBeeMallOrderItem> orderItems = new ArrayList<>();
        for (NewBeeMallShoppingCartItemVO item : items) {
            NewBeeMallOrderItem orderItem = new NewBeeMallOrderItem();
            BeanUtil.copyProperties(item, orderItem);
            orderItem.setOrderId(newBeeMallOrder.getOrderId());
            orderItems.add(orderItem);
        }
        if (orderItemMapper.insertBatch(orderItems) <= 0) {
            throw new RuntimeException("订单项插入失败");
        }

        log.info("异步落库成功, orderNo={}, orderId={}", orderNo, newBeeMallOrder.getOrderId());
    }

    /**
     * 回补 Redis 库存（异步失败时调用）
     */
    private void restoreStock(List<NewBeeMallShoppingCartItemVO> items) {
        for (NewBeeMallShoppingCartItemVO item : items) {
            String key = RedisConstants.STOCK_KEY_PREFIX + item.getGoodsId();
            try {
                Long result = stringRedisTemplate.execute(stockIncrementScript, List.of(key), String.valueOf(item.getGoodsCount()));
                log.warn("Redis 库存已回补, goodsId={}, count={}, result={}", item.getGoodsId(), item.getGoodsCount(), result);
            } catch (Exception e) {
                log.error("Redis 库存回补失败, goodsId={}", item.getGoodsId(), e);
            }
        }
    }

    /**
     * Redis Lua 原子扣减库存（同步调用）
     *
     * @param goodsId   商品 ID
     * @param goodsCount 扣减数量
     * @return 1-成功 0-库存不足 -1-缓存未命中
     */
    public long decrementStock(Long goodsId, int goodsCount) {
        String key = RedisConstants.STOCK_KEY_PREFIX + goodsId;
        Long result = stringRedisTemplate.execute(stockDecrementScript, List.of(key), String.valueOf(goodsCount));
        return result != null ? result : -1;
    }

    /**
     * 从 DB 加载库存到 Redis（缓存未命中时调用）
     */
    public void loadStockToCache(Long goodsId) {
        String key = RedisConstants.STOCK_KEY_PREFIX + goodsId;
        ltd.newbee.mall.entity.NewBeeMallGoods goods = goodsMapper.selectByPrimaryKey(goodsId);
        if (goods != null) {
            stringRedisTemplate.opsForValue().set(key, String.valueOf(goods.getStockNum()));
            log.debug("Redis 库存已加载, goodsId={}, stock={}", goodsId, goods.getStockNum());
        }
    }

    /**
     * 重建 Redis 库存缓存（Admin 修改库存时调用，阻塞式）
     */
    public void rebuildStockCache(Long goodsId) {
        loadStockToCache(goodsId);
    }

    /**
     * 删除 Redis 库存缓存（商品下架时调用）
     */
    public void deleteStockCache(Long goodsId) {
        String key = RedisConstants.STOCK_KEY_PREFIX + goodsId;
        stringRedisTemplate.delete(key);
        log.debug("Redis 库存缓存已删除, goodsId={}", goodsId);
    }
}
