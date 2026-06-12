package ltd.newbee.mall.common;

/**
 * RabbitMQ 常量定义
 */
public class RabbitMQConstants {

    /** 订单交换机（direct） */
    public static final String ORDER_EXCHANGE = "order.exchange";

    /** 订单落库队列 */
    public static final String ORDER_QUEUE = "order.queue";

    /** 订单死信交换机 */
    public static final String ORDER_DLX = "order.dlx";

    /** 订单死信队列 */
    public static final String ORDER_DLQ = "order.dlq";

    /** 订单创建 routing key */
    public static final String ORDER_CREATE_KEY = "order.create";

    /** 订单延迟取消队列（无消费者，TTL 过期后进死信） */
    public static final String ORDER_DELAY_QUEUE = "order.cancel.delay";

    /** 订单取消队列（消费死信转发的取消消息） */
    public static final String ORDER_CANCEL_QUEUE = "order.cancel.queue";

    /** 订单取消 routing key */
    public static final String ORDER_CANCEL_KEY = "order.cancel";
}
