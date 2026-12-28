package com.movie.service;

import com.movie.common.PageResult;
import com.movie.dto.CinemaSaveDTO;
import com.movie.dto.HallSaveDTO;
import com.movie.query.CinemaQuery;
import com.movie.query.HallQuery;
import com.movie.vo.AdminCinemaVO;
import com.movie.vo.AdminHallVO;

import java.util.Map;

/**
 * 管理端影院与影厅服务
 */
public interface AdminCinemaService {

    PageResult<AdminCinemaVO> pageCinemas(CinemaQuery query);

    Map<String, Object> getOptions();

    AdminCinemaVO getCinemaDetail(Long id);

    AdminCinemaVO createCinema(CinemaSaveDTO dto);

    AdminCinemaVO updateCinema(Long id, CinemaSaveDTO dto);

    AdminCinemaVO updateCinemaStatus(Long id, Integer status);

    void deleteCinema(Long id);

    PageResult<AdminHallVO> pageHalls(HallQuery query);

    AdminHallVO getHallDetail(Long id);

    AdminHallVO createHall(HallSaveDTO dto);

    AdminHallVO updateHall(Long id, HallSaveDTO dto);

    AdminHallVO updateHallStatus(Long id, Integer status);

    void deleteHall(Long id);
}
