package com.movie.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.movie.entity.Hall;
import com.movie.vo.AdminHallVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 影厅表 Mapper
 */
@Mapper
public interface HallMapper extends BaseMapper<Hall> {

    List<AdminHallVO> pageAdminHalls(IPage<AdminHallVO> page,
                                     @Param("cinemaId") Long cinemaId,
                                     @Param("name") String name,
                                     @Param("status") Integer status,
                                     @Param("seatType") String seatType,
                                     @Param("sortBy") String sortBy,
                                     @Param("ascending") boolean ascending);

    AdminHallVO selectAdminHallById(@Param("hallId") Long hallId);

    Long countSeats(@Param("hallId") Long hallId);

    Long countSchedules(@Param("hallId") Long hallId);

    Long countScheduleSeats(@Param("hallId") Long hallId);

    Long countHallsByCinema(@Param("cinemaId") Long cinemaId);

    /** 零引用时物理删除，避免唯一键阻碍同名重建 */
    int physicalDeleteById(@Param("hallId") Long hallId);
}
