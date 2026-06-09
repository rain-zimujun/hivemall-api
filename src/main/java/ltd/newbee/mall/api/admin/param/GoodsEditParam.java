/**
 * 严肃声明：
 * 开源版本请务必保留此注释头信息，若删除我方将保留所有法律责任追究！
 * 本软件已申请软件著作权，受国家版权局知识产权以及国家计算机软件著作权保护！
 * 可正常分享和学习源码，不得用于违法犯罪活动，违者必究！
 * Copyright (c) 2019-2021 十三 all rights reserved.
 * 版权所有，侵权必究！
 */
package ltd.newbee.mall.api.admin.param;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.hibernate.validator.constraints.Length;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

@Data
public class GoodsEditParam {

    @Schema(description = "待修改商品id")
    @NotNull(message = "商品id不能为空")
    @DecimalMin(value = "1", message = "商品id不能为空")
    private Long goodsId;

    @Schema(description = "商品名称")
    @NotEmpty(message = "商品名称不能为空")
    @Length(max = 128, message = "商品名称内容过长")
    private String goodsName;

    @Schema(description = "商品简介")
    @NotEmpty(message = "商品简介不能为空")
    @Length(max = 200, message = "商品简介内容过长")
    private String goodsIntro;

    @Schema(description = "分类id")
    @NotNull(message = "分类id不能为空")
    @DecimalMin(value = "1", message = "分类id最低为1")
    private Long goodsCategoryId;

    @Schema(description = "商品主图")
    @NotEmpty(message = "商品主图不能为空")
    private String goodsCoverImg;

    @Schema(description = "商品原价")
    @NotNull(message = "商品原价不能为空")
    @DecimalMin(value = "0.01", message = "商品原价最低为0.01")
    @DecimalMax(value = "9999999.99", message = "商品原价最高为9999999.99")
    private BigDecimal originalPrice;

    @Schema(description = "商品售价")
    @NotNull(message = "商品售价不能为空")
    @DecimalMin(value = "0.01", message = "商品售价最低为0.01")
    @DecimalMax(value = "9999999.99", message = "商品售价最高为9999999.99")
    private BigDecimal sellingPrice;

    @Schema(description = "库存")
    @NotNull(message = "库存不能为空")
    @DecimalMin(value = "1", message = "库存最低为1")
    @DecimalMax(value = "100000", message = "库存最高为100000")
    private Integer stockNum;

    @Schema(description = "商品标签")
    @NotEmpty(message = "商品标签不能为空")
    @Length(max = 16, message = "商品标签内容过长")
    private String tag;

    private Byte goodsSellStatus;

    @Schema(description = "商品详情")
    @NotEmpty(message = "商品详情不能为空")
    private String goodsDetailContent;
}
