package ltd.newbee.mall.core;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import ltd.newbee.mall.api.mall.vo.NewBeeMallShoppingCartItemVO;
import ltd.newbee.mall.common.RabbitMQConstants;
import ltd.newbee.mall.common.RedisConstants;
import ltd.newbee.mall.dao.NewBeeMallGoodsMapper;
import ltd.newbee.mall.entity.MallUser;
import ltd.newbee.mall.entity.MallUserAddress;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

/**
 * 订单异步处理器
 * <p>
 * 同步完成 Redis 扣库存后，发送 MQ 消息触发异步落库。
 * 同时提供 Redis 库存缓存的原子扣减/加载/删除方法。
 */
@Slf4j
@Component
public class OrderAsyncProcessor implements InitializingBean {

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Autowired
    private NewBeeMallGoodsMapper goodsMapper;

    @Autowired
    private ObjectMapper objectMapper;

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
     * 发送 MQ 消息触发异步落库
     */
    public void sendOrderMessage(String orderNo, MallUser loginMallUser, MallUserAddress address,
                                 List<NewBeeMallShoppingCartItemVO> items, BigDecimal priceTotal) {
        try {
            OrderMessage message = new OrderMessage(orderNo, loginMallUser.getUserId(), address, items, priceTotal);
            String json = objectMapper.writeValueAsString(message);
            rabbitTemplate.convertAndSend(RabbitMQConstants.ORDER_EXCHANGE,
                    RabbitMQConstants.ORDER_CREATE_KEY, json);
            log.info("MQ 消息已发送, orderNo={}", orderNo);
        } catch (JsonProcessingException e) {
            log.error("MQ 消息序列化失败, orderNo={}", orderNo, e);
            throw new RuntimeException("订单消息序列化失败", e);
        }
    }

    /**
     * Redis Lua 原子扣减库存（同步调用）
     *
     * @param goodsId    商品 ID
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
