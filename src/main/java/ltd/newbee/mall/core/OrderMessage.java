package ltd.newbee.mall.core;

import ltd.newbee.mall.api.mall.vo.NewBeeMallShoppingCartItemVO;
import ltd.newbee.mall.entity.MallUserAddress;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 订单落库消息体
 * <p>
 * 同步扣完 Redis 库存后，发送此消息到 MQ，消费者异步完成 DB 落库。
 */
@Data
@AllArgsConstructor
public class OrderMessage implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 订单号 */
    private String orderNo;

    /** 用户 ID */
    private Long userId;

    /** 收货地址快照 */
    private MallUserAddress address;

    /** 购物项列表 */
    private List<NewBeeMallShoppingCartItemVO> items;

    /** 订单总价 */
    private BigDecimal priceTotal;
}
