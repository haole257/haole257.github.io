package com.movie.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.movie.entity.Seat;
import com.movie.vo.SeatStatsVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 座位表 Mapper
 */
@Mapper
public interface SeatMapper extends BaseMapper<Seat> {

    /** 新增影厅时批量生成座位矩阵 */
    int batchInsertSeats(@Param("list") List<Seat> seats);

    /** 按影厅查询座位矩阵（只读预览，A3 座位管理复用） */
    List<Seat> selectMatrix(@Param("hallId") Long hallId);

    Long countByHall(@Param("hallId") Long hallId);

    /** 物理删除影厅时的从属座位清理（仅限零场次引用） */
    int physicalDeleteByHall(@Param("hallId") Long hallId);

    /** 单条聚合统计座位模板状态与类型分布 */
    SeatStatsVO selectSeatStats(@Param("hallId") Long hallId);

    /** 维修座位数 */
    Long countRepairByHall(@Param("hallId") Long hallId);

    /** 影厅下场次座位引用数（重置前置保护） */
    Long countScheduleSeatRefs(@Param("hallId") Long hallId);

    /** 影厅下订单明细引用数（重置前置保护） */
    Long countOrderItemRefs(@Param("hallId") Long hallId);

    /** 批量更新座位模板状态 */
    int updateStatusByIds(@Param("ids") List<Long> ids, @Param("status") Integer status);

    /** 批量更新座位类型 */
    int updateTypeByIds(@Param("ids") List<Long> ids, @Param("seatType") Integer seatType);

    /**
     * 受保护地同步座位模板状态到现有未开场场次的空闲座位。
     * 仅更新状态 0/4、未锁座、无订单关联的行，且场次售票中且未开场；返回受影响座位数。
     * seatIds 为空时同步整厅。
     */
    int syncScheduleSeatStatus(@Param("hallId") Long hallId,
                               @Param("seatIds") List<Long> seatIds,
                               @Param("status") Integer status);

    /** 统计同步将触及的未开场场次数 */
    Long countAffectedSchedules(@Param("hallId") Long hallId,
                                @Param("seatIds") List<Long> seatIds);

    /** 统计同步将触及的未锁空闲场次座位数 */
    Long countSyncableSeats(@Param("hallId") Long hallId,
                            @Param("seatIds") List<Long> seatIds);
}
