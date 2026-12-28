package com.movie.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 支付记录表 payment_record
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("payment_record")
public class PaymentRecord extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String paymentNo;
    private String orderNo;
    private Long userId;
    private BigDecimal amount;
    private String payMethod;

    /** 支付状态：0-待支付，1-支付成功，2-支付失败，3-已退款 */
    private Integer payStatus;

    private String transactionNo;
    private LocalDateTime payTime;
    private LocalDateTime callbackTime;
}
