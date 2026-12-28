package com.movie.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * 管理端新增/编辑影厅请求参数
 * 结构字段（cinemaId / rowCount / columnCount）在已生成座位或存在排片时由 Service 锁定。
 */
@Data
public class HallSaveDTO implements Serializable {

    @NotNull(message = "请选择所属影院")
    private Long cinemaId;

    @NotBlank(message = "请填写影厅名称")
    @Size(max = 50, message = "影厅名称不能超过 50 个字符")
    private String name;

    /** 座位排数，1~26（A~Z 座位编码上限） */
    @NotNull(message = "请填写座位排数")
    @Min(value = 1, message = "座位排数不能小于 1")
    @Max(value = 26, message = "座位排数不能超过 26")
    private Integer rowCount;

    /** 每排座位数，1~30 */
    @NotNull(message = "请填写每排座位数")
    @Min(value = 1, message = "每排座位数不能小于 1")
    @Max(value = 30, message = "每排座位数不能超过 30")
    private Integer columnCount;

    @NotBlank(message = "请选择影厅类型")
    @Size(max = 50, message = "影厅类型不能超过 50 个字符")
    private String seatType;

    /** 影厅状态：0-停用，1-启用 */
    @NotNull(message = "请选择影厅状态")
    @Min(value = 0, message = "影厅状态不合法")
    @Max(value = 1, message = "影厅状态不合法")
    private Integer status;
}
