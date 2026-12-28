package com.movie.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 管理端新增/编辑电影请求参数
 */
@Data
public class MovieSaveDTO implements Serializable {

    @NotBlank(message = "请填写电影名称")
    @Size(max = 100, message = "电影名称不能超过 100 个字符")
    private String name;

    @Size(max = 100, message = "原名不能超过 100 个字符")
    private String originalName;

    @NotNull(message = "请选择电影分类")
    private Long categoryId;

    @Size(max = 100, message = "导演不能超过 100 个字符")
    private String director;

    @Size(max = 500, message = "主演不能超过 500 个字符")
    private String actors;

    @NotNull(message = "请填写影片时长")
    @Min(value = 1, message = "影片时长不能小于 1 分钟")
    @Max(value = 600, message = "影片时长不能超过 600 分钟")
    private Integer duration;

    @Size(max = 50, message = "对白语言不能超过 50 个字符")
    private String language;

    @Size(max = 50, message = "制片地区不能超过 50 个字符")
    private String region;

    private LocalDate releaseDate;

    @Size(max = 255, message = "海报地址不能超过 255 个字符")
    private String posterUrl;

    @Size(max = 5000, message = "剧情简介不能超过 5000 个字符")
    private String description;

    @DecimalMin(value = "0.0", message = "评分不能低于 0.0")
    @DecimalMax(value = "10.0", message = "评分不能高于 10.0")
    @Digits(integer = 2, fraction = 1, message = "评分最多保留 1 位小数")
    private BigDecimal score;

    @NotNull(message = "请选择上映状态")
    @Min(value = 0, message = "上映状态不合法")
    @Max(value = 2, message = "上映状态不合法")
    private Integer status;

    @Min(value = 0, message = "热门标记不合法")
    @Max(value = 1, message = "热门标记不合法")
    private Integer hot;
}
