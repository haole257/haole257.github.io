package com.movie.vo;

import com.movie.entity.OrderItem;
import com.movie.entity.PaymentRecord;
import com.movie.entity.Ticket;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 订单详情视图（含明细、支付记录与电子票）
 */
@Data
public class OrderVO implements Serializable {

    private Long id;
    private String orderNo;
    private Long userId;
    private Long scheduleId;
    private Long movieId;
    private String movieName;
    private String posterUrl;
    private String cinemaName;
    private String hallName;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private BigDecimal totalAmount;
    private BigDecimal originalAmount;
    private BigDecimal payAmount;
    private BigDecimal refundAmount;
    private BigDecimal discountAmount;
    private Long couponId;
    private Long userCouponId;
    /** 优惠券名称（仅用于展示） */
    private String couponName;
    private Integer orderStatus;
    private Integer payStatus;
    private LocalDateTime payTime;
    private LocalDateTime cancelTime;
    private LocalDateTime expireTime;
    private LocalDateTime refundTime;
    private String remark;
    private LocalDateTime createTime;

    private List<OrderItem> items;
    private List<Ticket> tickets;
    private PaymentRecord payment;
}
