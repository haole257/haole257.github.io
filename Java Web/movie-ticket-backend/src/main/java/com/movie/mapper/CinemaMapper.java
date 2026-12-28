package com.movie.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.movie.entity.Cinema;
import com.movie.vo.AdminCinemaVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 影院表 Mapper
 */
@Mapper
public interface CinemaMapper extends BaseMapper<Cinema> {

    List<AdminCinemaVO> pageAdminCinemas(IPage<AdminCinemaVO> page,
                                         @Param("name") String name,
                                         @Param("status") Integer status,
                                         @Param("sortBy") String sortBy,
                                         @Param("ascending") boolean ascending);

    AdminCinemaVO selectAdminCinemaById(@Param("cinemaId") Long cinemaId);

    Long countHalls(@Param("cinemaId") Long cinemaId);

    Long countSchedules(@Param("cinemaId") Long cinemaId);
}
