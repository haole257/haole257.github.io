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

/**
 * 管理端新增/编辑影院请求参数
 */
@Data
public class CinemaSaveDTO implements Serializable {

    @NotBlank(message = "请填写影院名称")
    @Size(max = 100, message = "影院名称不能超过 100 个字符")
    private String name;

    @NotBlank(message = "请填写影院地址")
    @Size(max = 255, message = "影院地址不能超过 255 个字符")
    private String address;

    @Size(max = 30, message = "联系电话不能超过 30 个字符")
    private String phone;

    @DecimalMin(value = "-180.0", message = "经度不合法")
    @DecimalMax(value = "180.0", message = "经度不合法")
    @Digits(integer = 3, fraction = 6, message = "经度最多保留 6 位小数")
    private BigDecimal longitude;

    @DecimalMin(value = "-90.0", message = "纬度不合法")
    @DecimalMax(value = "90.0", message = "纬度不合法")
    @Digits(integer = 2, fraction = 6, message = "纬度最多保留 6 位小数")
    private BigDecimal latitude;

    /** 影院状态：0-停业，1-营业 */
    @NotNull(message = "请选择影院状态")
    @Min(value = 0, message = "影院状态不合法")
    @Max(value = 1, message = "影院状态不合法")
    private Integer status;
}
