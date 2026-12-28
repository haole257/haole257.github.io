package com.movie.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * 管理端电影分类请求参数
 */
@Data
public class MovieCategorySaveDTO implements Serializable {

    @NotBlank(message = "请填写分类名称")
    @Size(max = 50, message = "分类名称不能超过 50 个字符")
    private String name;

    @Min(value = 0, message = "排序值不能小于 0")
    @Max(value = 9999, message = "排序值不能超过 9999")
    private Integer sort;

    @Min(value = 0, message = "分类状态不合法")
    @Max(value = 1, message = "分类状态不合法")
    private Integer status;
}
