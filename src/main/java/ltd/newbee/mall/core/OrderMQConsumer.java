package ltd.newbee.mall.core;

import com.fasterxml.jackson.databind.ObjectMapper;
import cn.hutool.core.bean.BeanUtil;
import ltd.newbee.mall.api.mall.vo.NewBeeMallShoppingCartItemVO;
import ltd.newbee.mall.common.RabbitMQConstants;
import ltd.newbee.mall.common.RedisConstants;
import ltd.newbee.mall.dao.NewBeeMallGoodsMapper;
import ltd.newbee.mall.dao.NewBeeMallOrderAddressMapper;
import ltd.newbee.mall.dao.NewBeeMallOrderItemMapper;
import ltd.newbee.mall.dao.NewBeeMallOrderMapper;
import ltd.newbee.mall.dao.NewBeeMallShoppingCartItemMapper;
import ltd.newbee.mall.common.NewBeeMallOrderStatusEnum;
import ltd.newbee.mall.entity.NewBeeMallOrder;
import ltd.newbee.mall.entity.NewBeeMallOrderAddress;
import ltd.newbee.mall.entity.NewBeeMallOrderItem;
import ltd.newbee.mall.entity.StockNumDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 订单 MQ 消费者
 * <p>
 * 监听 order.queue，收到消息后执行 DB 落库。
 * 自带幂等检查 + 唯一索引兜底，确保重复投递不会产生重复订单。
 */
@Slf4j
@Component
public class OrderMQConsumer {

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private RabbitTemplate rabbitTemplate;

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

    @RabbitListener(queues = RabbitMQConstants.ORDER_QUEUE)
    @Transactional(rollbackFor = Exception.class)
    public void handleOrderCreate(Message message) {
        String body = new String(message.getBody());
        OrderMessage orderMsg;
        try {
            orderMsg = objectMapper.readValue(body, OrderMessage.class);
        } catch (Exception e) {
            log.error("订单消息反序列化失败, body={}", body, e);
            // 解析失败直接丢弃，不重试（不可能恢复）
            return;
        }

        String orderNo = orderMsg.getOrderNo();
        log.info("消费者收到订单消息, orderNo={}", orderNo);

        // ① 幂等检查：订单已存在则跳过
        if (orderMapper.selectByOrderNo(orderNo) != null) {
            log.info("订单已存在, 跳过重复消费, orderNo={}", orderNo);
            return;
        }

        try {
            // ② 删除购物车
            List<Long> itemIdList = orderMsg.getItems().stream()
                    .map(NewBeeMallShoppingCartItemVO::getCartItemId)
                    .collect(Collectors.toList());
            if (!itemIdList.isEmpty()) {
                shoppingCartItemMapper.deleteBatch(itemIdList);
            }

            // ③ 插入订单
            NewBeeMallOrder newOrder = new NewBeeMallOrder();
            newOrder.setOrderNo(orderNo);
            newOrder.setUserId(orderMsg.getUserId());
            newOrder.setTotalPrice(orderMsg.getPriceTotal());
            newOrder.setExtraInfo("");
            orderMapper.insertSelective(newOrder);

            // ④ 插入订单地址快照
            NewBeeMallOrderAddress orderAddress = new NewBeeMallOrderAddress();
            BeanUtil.copyProperties(orderMsg.getAddress(), orderAddress);
            orderAddress.setOrderId(newOrder.getOrderId());
            orderAddressMapper.insertSelective(orderAddress);

            // ⑤ 插入订单项快照
            List<NewBeeMallOrderItem> orderItems = new ArrayList<>();
            for (NewBeeMallShoppingCartItemVO item : orderMsg.getItems()) {
                NewBeeMallOrderItem orderItem = new NewBeeMallOrderItem();
                BeanUtil.copyProperties(item, orderItem);
                orderItem.setOrderId(newOrder.getOrderId());
                orderItems.add(orderItem);
            }
            orderItemMapper.insertBatch(orderItems);

            log.info("订单落库成功, orderNo={}, orderId={}", orderNo, newOrder.getOrderId());

            // ⑥ 发送延迟取消消息（30 分钟后过期 → 死信 → 取消队列 → 检查并关单）
            rabbitTemplate.convertAndSend("", RabbitMQConstants.ORDER_DELAY_QUEUE, orderNo, msg -> {
                msg.getMessageProperties().setExpiration("1800000"); // 30 分钟
                return msg;
            });
            log.info("延迟取消消息已发送, orderNo={}", orderNo);

        } catch (DuplicateKeyException e) {
            // 唯一索引兜底：同 orderNo 已存在，说明是网络重投，直接吞掉
            log.warn("订单号重复(网络重投), 忽略, orderNo={}", orderNo, e);

        } catch (Exception e) {
            // 其他异常 → 回补 Redis 库存
            log.error("订单落库失败, 回补库存, orderNo={}", orderNo, e);
            restoreStock(orderMsg.getItems());
            // 抛异常触发 auto nack → 重试
            throw new RuntimeException("订单落库失败, orderNo=" + orderNo, e);
        }
    }

    /**
     * 死信队列监听（自动声明 DLX + DLQ）
     */
    @RabbitListener(queues = RabbitMQConstants.ORDER_DLQ)
    public void handleDeadLetter(Message message) {
        log.error("收到死信消息, body={}", new String(message.getBody()));
        // 死信消息暂不做自动处理，留待人工巡视
    }

    /**
     * 订单超时取消消费者
     * <p>
     * 监听 order.cancel.queue，收到的是从 order.cancel.delay 过期转发的消息。
     * 检查订单是否仍为"待支付"状态，是则自动关单 + 恢复库存。
     */
    @RabbitListener(queues = RabbitMQConstants.ORDER_CANCEL_QUEUE)
    @Transactional(rollbackFor = Exception.class)
    public void handleOrderCancel(Message message) {
        String orderNo = new String(message.getBody());
        log.info("收到超时取消消息, orderNo={}", orderNo);

        NewBeeMallOrder order = orderMapper.selectByOrderNo(orderNo);
        if (order == null) {
            log.warn("订单不存在, orderNo={}", orderNo);
            return;
        }
        // 只取消未支付的订单
        if (order.getOrderStatus() != NewBeeMallOrderStatusEnum.ORDER_PRE_PAY.getOrderStatus()) {
            log.info("订单已支付或已取消, 跳过, orderNo={}", orderNo);
            return;
        }

        // 关单 + 恢复库存
        orderMapper.closeOrder(Collections.singletonList(order.getOrderId()),
                NewBeeMallOrderStatusEnum.ORDER_CLOSED_BY_EXPIRED.getOrderStatus());
        recoverStockNum(Collections.singletonList(order.getOrderId()));
        log.info("订单超时已取消, orderNo={}", orderNo);
    }

    /**
     * 恢复库存（DB + Redis）
     */
    private void recoverStockNum(List<Long> orderIds) {
        List<NewBeeMallOrderItem> orderItems = orderItemMapper.selectByOrderIds(orderIds);
        List<StockNumDTO> stockNumDTOS = cn.hutool.core.bean.BeanUtil.copyToList(orderItems, StockNumDTO.class);
        goodsMapper.recoverStockNum(stockNumDTOS);
        for (StockNumDTO dto : stockNumDTOS) {
            String key = RedisConstants.STOCK_KEY_PREFIX + dto.getGoodsId();
            stringRedisTemplate.opsForValue().increment(key, dto.getGoodsCount());
        }
    }

    /**
     * 回补 Redis 库存（异步落库失败时使用）
     */
    private void restoreStock(List<NewBeeMallShoppingCartItemVO> items) {
        for (NewBeeMallShoppingCartItemVO item : items) {
            String key = RedisConstants.STOCK_KEY_PREFIX + item.getGoodsId();
            try {
                stringRedisTemplate.opsForValue().increment(key, item.getGoodsCount());
                log.warn("Redis 库存已回补, goodsId={}, count={}", item.getGoodsId(), item.getGoodsCount());
            } catch (Exception e) {
                log.error("Redis 库存回补失败, goodsId={}", item.getGoodsId(), e);
            }
        }
    }
}
