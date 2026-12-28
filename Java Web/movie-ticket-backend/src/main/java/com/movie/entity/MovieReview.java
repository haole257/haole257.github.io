package com.movie.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 电影评价表 movie_review
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("movie_review")
public class MovieReview extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long movieId;

    private Long userId;

    private Long orderId;

    /** 评分：1~5 星 */
    private Integer rating;

    private String content;

    /** 评价状态：0-隐藏/待审核，1-正常显示 */
    private Integer status;

    private Long auditUserId;

    private LocalDateTime auditTime;
}
