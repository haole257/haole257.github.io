package com.movie.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 评价点赞与举报表 review_like
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("review_like")
public class ReviewLike extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long reviewId;

    private Long userId;

    /** 类型：1-点赞，2-举报 */
    private Integer likeType;

    private String reason;
}
