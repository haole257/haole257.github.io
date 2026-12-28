package com.movie.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 管理端会员等级规则保存参数
 */
@Data
public class MemberLevelSaveDTO implements Serializable {

    @NotBlank(message = "请填写等级编码")
    @Size(max = 30, message = "等级编码不能超过 30 个字符")
    private String code;

    @NotBlank(message = "请填写等级名称")
    @Size(max = 50, message = "等级名称不能超过 50 个字符")
    private String name;

    @NotNull(message = "请填写等级数值")
    @Min(value = 1, message = "等级数值不能小于 1")
    private Integer levelValue;

    @Min(value = 0, message = "成长值下限不能为负")
    private Integer minGrowth = 0;

    @DecimalMin(value = "0.00", message = "累计消费下限不能为负")
    private BigDecimal minAmount = BigDecimal.ZERO;

    @Min(value = 0, message = "订单数下限不能为负")
    private Integer minOrders = 0;

    @NotNull(message = "请填写购票折扣")
    @DecimalMin(value = "0.10", message = "折扣不合法")
    private BigDecimal discountRate = BigDecimal.TEN;

    @DecimalMin(value = "0.00", message = "积分倍率不能为负")
    private BigDecimal pointRate = BigDecimal.ONE;

    private Integer refundFeeWaive = 0;

    private Integer priorityBooking = 0;

    @Size(max = 500, message = "权益说明不能超过 500 个字符")
    private String benefits;

    private Integer sort = 0;

    private Integer status = 1;
}
