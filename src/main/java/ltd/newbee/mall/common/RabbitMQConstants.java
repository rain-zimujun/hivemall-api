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
}
