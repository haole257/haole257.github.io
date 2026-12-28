package com.movie.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 用户端申请改签请求参数
 */
@Data
public class ChangeApplyDTO implements Serializable {

    @NotBlank(message = "请填写原订单号")
    private String orderNo;

    @NotNull(message = "请选择改签后的场次")
    private Long newScheduleId;

    /** 可选：指定新场次座位 ID；留空由系统按可选座位顺序自动分配 */
    private List<Long> newSeatIds;
}
