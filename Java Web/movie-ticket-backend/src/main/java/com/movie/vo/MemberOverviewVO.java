package com.movie.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 会员与积分总览统计
 */
@Data
public class MemberOverviewVO implements Serializable {

    private Long levelCount = 0L;
    private Long memberUserCount = 0L;
    private Long totalBalance = 0L;
    private Long totalEarned = 0L;
    private Long totalUsed = 0L;
    private Long pointRecordCount = 0L;
}
