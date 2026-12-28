package com.movie.dto;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 临时锁座请求参数
 */
@Data
public class SeatLockDTO implements Serializable {

    @NotEmpty(message = "请至少选择一个座位")
    private List<Long> seatIds;
}
