package com.movie.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * 用户端发表电影评价请求参数
 */
@Data
public class ReviewPublishDTO implements Serializable {

    @NotNull(message = "请选择电影")
    private Long movieId;

    /** 可选关联订单：用于校验观影后评价 */
    private Long orderId;

    @NotNull(message = "请打分")
    @Min(value = 1, message = "评分不能低于 1 星")
    @Max(value = 5, message = "评分不能高于 5 星")
    private Integer rating;

    @NotBlank(message = "请填写评价内容")
    @Size(min = 5, max = 500, message = "评价内容须为 5~500 个字符")
    private String content;
}
