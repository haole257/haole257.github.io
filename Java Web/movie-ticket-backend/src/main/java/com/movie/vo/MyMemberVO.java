package com.movie.vo;

import com.movie.entity.PointRecord;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 用户端个人会员与积分视图
 */
@Data
public class MyMemberVO implements Serializable {

    private Long levelId;
    private String levelCode;
    private String levelName;
    private BigDecimal discountRate;
    private String benefits;

    private Long growthValue = 0L;
    private Integer balance = 0;
    private Integer totalEarned = 0;
    private Integer totalUsed = 0;

    /** 最近积分流水 */
    private List<PointRecord> recentRecords = new ArrayList<>();
}
