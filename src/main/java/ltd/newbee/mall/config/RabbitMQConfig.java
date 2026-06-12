package ltd.newbee.mall.config;

import ltd.newbee.mall.common.RabbitMQConstants;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RabbitMQ 队列/交换机/死信声明
 */
@Configuration
public class RabbitMQConfig {

    /** 订单落库队列（附加死信交换机） */
    @Bean
    public Queue orderQueue() {
        return QueueBuilder.durable(RabbitMQConstants.ORDER_QUEUE)
                .deadLetterExchange(RabbitMQConstants.ORDER_DLX)
                .build();
    }

    /** 订单死信队列 */
    @Bean
    public Queue orderDlq() {
        return QueueBuilder.durable(RabbitMQConstants.ORDER_DLQ).build();
    }

    /** 订单交换机（direct） */
    @Bean
    public DirectExchange orderExchange() {
        return new DirectExchange(RabbitMQConstants.ORDER_EXCHANGE);
    }

    /** 订单死信交换机（direct） */
    @Bean
    public DirectExchange orderDlx() {
        return new DirectExchange(RabbitMQConstants.ORDER_DLX);
    }

    /** 订单队列绑定 */
    @Bean
    public Binding orderBinding() {
        return BindingBuilder.bind(orderQueue())
                .to(orderExchange())
                .with(RabbitMQConstants.ORDER_CREATE_KEY);
    }
}
