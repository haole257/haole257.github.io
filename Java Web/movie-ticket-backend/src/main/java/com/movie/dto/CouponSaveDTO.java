package com.movie.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 管理端新增 / 编辑优惠券请求参数
 */
@Data
public class CouponSaveDTO implements Serializable {

    @NotBlank(message = "优惠券名称不能为空")
    @Size(max = 100, message = "优惠券名称不能超过 100 个字符")
    private String name;

    @NotNull(message = "券类型不能为空")
    private Integer couponType;

    @DecimalMin(value = "0.00", message = "券面值不能为负数")
    private BigDecimal faceValue;

    @DecimalMin(value = "0.01", message = "折扣率须大于 0")
    @DecimalMax(value = "9.99", message = "折扣率须小于 10 折")
    private BigDecimal discountRate;

    @DecimalMin(value = "0.00", message = "使用门槛不能为负数")
    private BigDecimal minAmount;

    @DecimalMin(value = "0.00", message = "最高优惠金额不能为负数")
    private BigDecimal maxDiscount;

    @NotNull(message = "适用范围不能为空")
    private Integer scopeType;

    @Size(max = 500, message = "适用范围 ID 列表不能超过 500 个字符")
    private String scopeIds;

    @Min(value = 0, message = "发放总量不能为负数")
    private Integer totalCount;

    @Min(value = 1, message = "每人限领数量不能小于 1")
    private Integer perUserLimit;

    @NotNull(message = "有效期类型不能为空")
    private Integer validType;

    private LocalDateTime startTime;
    private LocalDateTime endTime;

    @Min(value = 1, message = "有效天数不能小于 1")
    private Integer validDays;

    private Integer status;

    @Size(max = 500, message = "使用说明不能超过 500 个字符")
    private String description;
}
