package com.movie.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;

/**
 * 管理员退票审核参数
 */
@Data
public class RefundAuditDTO implements Serializable {

    @NotNull(message = "审核结果不能为空")
    private Boolean approve;
}
