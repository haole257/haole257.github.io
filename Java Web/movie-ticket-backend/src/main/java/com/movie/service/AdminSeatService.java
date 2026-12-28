package com.movie.service;

import com.movie.common.PageResult;
import com.movie.dto.SeatBatchDTO;
import com.movie.dto.SeatStatusDTO;
import com.movie.query.HallQuery;
import com.movie.vo.SeatHallVO;
import com.movie.vo.SeatMatrixVO;
import com.movie.vo.SeatStatsVO;

import java.util.List;
import java.util.Map;

/**
 * 管理端座位管理服务
 *
 * 核心口径：seat.status 仅允许 0-可选 / 4-维修不可售；
 * 变更状态时受保护同步到未开场、未锁座、无订单的场次座位；
 * 不提供单座删除，矩阵重置必须零排片/场次座位/订单明细引用。
 */
public interface AdminSeatService {

    /** 下拉选项与座位状态/类型字典 */
    Map<String, Object> getOptions();

    /** 影厅座位概览分页 */
    PageResult<SeatHallVO> pageSeatHalls(HallQuery query);

    /** 影厅座位统计与受影响场次数 */
    SeatStatsVO getSummary(Long hallId);

    /** 按排分组的座位矩阵 */
    SeatMatrixVO getMatrix(Long hallId);

    /** 空矩阵补生成（seatCount == 0） */
    SeatMatrixVO generateMatrix(Long hallId);

    /** 零引用时重置矩阵（物理删除后按影厅结构重建） */
    SeatMatrixVO resetMatrix(Long hallId);

    /** 单座模板状态切换（0↔4） */
    Map<String, Object> patchSeatStatus(Long seatId, SeatStatusDTO dto);

    /** 批量模板状态切换（按 seatIds / rowNo / typeScope） */
    Map<String, Object> patchSeatsStatusBatch(SeatBatchDTO dto);

    /** 单座类型修改（0/1/2） */
    Map<String, Object> patchSeatType(Long seatId, Integer seatType);

    /** 批量类型修改（按 seatIds / rowNo / typeScope） */
    Map<String, Object> patchSeatsTypeBatch(SeatBatchDTO dto);

    /** 批量操作前的同步影响预览 */
    Map<String, Object> getSyncPreview(Long hallId, List<Long> seatIds);
}
