package com.movie.vo;

import com.movie.entity.MovieReview;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/**
 * 评价视图（含电影、用户、点赞数与当前用户点赞状态）
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class ReviewVO extends MovieReview implements Serializable {

    private String movieTitle;

    private String username;

    private String nickname;

    private Long likeCount = 0L;

    private Boolean likedByMe = false;
}
