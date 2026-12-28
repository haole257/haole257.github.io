package com.movie.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 管理端会员用户视图：账号 + 等级 + 积分账户 + 消费聚合
 */
@Data
public class MemberUserVO implements Serializable {

    private Long userId;
    private String username;
    private String nickname;
    private String phone;
    private Integer status;
    private LocalDateTime createTime;

    private Long memberLevelId;
    private String levelName;
    private String levelCode;
    private BigDecimal discountRate;
    private Long growthValue = 0L;

    private Integer balance = 0;
    private Integer totalEarned = 0;
    private Integer totalUsed = 0;
    private Integer totalExpired = 0;

    private Long totalOrders = 0L;
    private BigDecimal totalAmount = BigDecimal.ZERO;
}
