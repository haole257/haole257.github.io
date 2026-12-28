package com.movie.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.movie.common.PageResult;
import com.movie.dto.ScheduleSaveDTO;
import com.movie.dto.ScheduleStatusDTO;
import com.movie.entity.Cinema;
import com.movie.entity.Hall;
import com.movie.entity.Movie;
import com.movie.entity.Schedule;
import com.movie.enums.ResultCode;
import com.movie.enums.ScheduleStatusEnum;
import com.movie.exception.BusinessException;
import com.movie.mapper.CinemaMapper;
import com.movie.mapper.HallMapper;
import com.movie.mapper.MovieMapper;
import com.movie.mapper.ScheduleMapper;
import com.movie.mapper.ScheduleSeatMapper;
import com.movie.query.PageQuery;
import com.movie.service.AdminScheduleService;
import com.movie.vo.AdminScheduleVO;
import com.movie.vo.ScheduleOptionsVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * 管理端排片场次服务实现
 * 数据一致性原则：
 * 1. 同一影厅时间区间不允许重叠（countOverlap）
 * 2. 新建场次同事务初始化 schedule_seat；切换影厅时先删旧座位再按新影厅重建
 * 3. 存在未取消订单或锁/售/退座位时，禁止修改核心字段、取消或删除场次
 */
@Service
@RequiredArgsConstructor
public class AdminScheduleServiceImpl implements AdminScheduleService {

    private final ScheduleMapper scheduleMapper;
    private final ScheduleSeatMapper scheduleSeatMapper;
    private final MovieMapper movieMapper;
    private final CinemaMapper cinemaMapper;
    private final HallMapper hallMapper;

    @Override
    public PageResult<AdminScheduleVO> pageSchedules(PageQuery query, Long movieId, Long cinemaId, Long hallId,
                                                     LocalDate dateFrom, LocalDate dateTo,
                                                     Integer status, Integer saleStatus) {
        if (dateFrom != null && dateTo != null && dateFrom.isAfter(dateTo)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "开始日期不能晚于结束日期");
        }
        IPage<AdminScheduleVO> page = new Page<>(query.getPageNum(), query.getPageSize());
        List<AdminScheduleVO> rows = scheduleMapper.pageAdminSchedules(
                page, movieId, cinemaId, hallId, dateFrom, dateTo, status, saleStatus);
        rows.forEach(this::fillEditable);
        return PageResult.of(rows, page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Override
    public ScheduleOptionsVO getOptions() {
        ScheduleOptionsVO options = new ScheduleOptionsVO();
        options.setMovies(movieMapper.selectList(Wrappers.<Movie>lambdaQuery()
                .eq(Movie::getStatus, 1)
                .orderByDesc(Movie::getHot)
                .orderByAsc(Movie::getId)));
        options.setCinemas(cinemaMapper.selectList(Wrappers.<Cinema>lambdaQuery()
                .eq(Cinema::getStatus, 1)
                .orderByAsc(Cinema::getId)));
        options.setHalls(hallMapper.selectList(Wrappers.<Hall>lambdaQuery()
                .eq(Hall::getStatus, 1)
                .orderByAsc(Hall::getCinemaId)
                .orderByAsc(Hall::getId)));
        return options;
    }

    @Override
    public AdminScheduleVO getDetail(Long id) {
        return getImpact(id);
    }

    @Override
    public AdminScheduleVO getImpact(Long id) {
        AdminScheduleVO vo = scheduleMapper.selectAdminScheduleById(id);
        if (vo == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "场次不存在");
        }
        fillEditable(vo);
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AdminScheduleVO createSchedule(ScheduleSaveDTO dto) {
        Movie movie = validateReferences(dto.getMovieId(), dto.getCinemaId(), dto.getHallId());
        LocalDateTime endTime = resolveEndTime(dto, movie);
        checkConflict(dto.getHallId(), dto.getStartTime(), endTime, null);

        Schedule schedule = new Schedule();
        schedule.setMovieId(dto.getMovieId());
        schedule.setCinemaId(dto.getCinemaId());
        schedule.setHallId(dto.getHallId());
        schedule.setStartTime(dto.getStartTime());
        schedule.setEndTime(endTime);
        schedule.setPrice(dto.getPrice());
        schedule.setStatus(ScheduleStatusEnum.SELLING.getCode());
        schedule.setScheduleType(dto.getScheduleType() == null ? 1 : dto.getScheduleType());
        schedule.setLanguageVersion(dto.getLanguageVersion() == null ? movie.getLanguage() : dto.getLanguageVersion());
        schedule.setRefundable(dto.getRefundable() == null ? 1 : dto.getRefundable());
        schedule.setChangeable(dto.getChangeable() == null ? 1 : dto.getChangeable());
        schedule.setSaleStatus(dto.getSaleStatus() == null ? 1 : dto.getSaleStatus());
        scheduleMapper.insert(schedule);

        int seats = scheduleSeatMapper.initSeatsForSchedule(schedule.getId(), dto.getHallId());
        if (seats <= 0) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "所选影厅尚未配置座位，无法排片");
        }
        return getImpact(schedule.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AdminScheduleVO updateSchedule(Long id, ScheduleSaveDTO dto) {
        Schedule existing = requireSchedule(id);
        if (Integer.valueOf(ScheduleStatusEnum.CANCELLED.getCode()).equals(existing.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "已取消的场次不能编辑");
        }
        Movie movie = validateReferences(dto.getMovieId(), dto.getCinemaId(), dto.getHallId());
        LocalDateTime endTime = resolveEndTime(dto, movie);

        boolean coreChanged = !Objects.equals(existing.getMovieId(), dto.getMovieId())
                || !Objects.equals(existing.getCinemaId(), dto.getCinemaId())
                || !Objects.equals(existing.getHallId(), dto.getHallId())
                || !Objects.equals(existing.getStartTime(), dto.getStartTime())
                || !Objects.equals(existing.getEndTime(), endTime);
        boolean hallChanged = !Objects.equals(existing.getHallId(), dto.getHallId());

        if (coreChanged) {
            checkProtected(id);
            checkConflict(dto.getHallId(), dto.getStartTime(), endTime, id);
        }

        Schedule update = new Schedule();
        update.setId(id);
        update.setMovieId(dto.getMovieId());
        update.setCinemaId(dto.getCinemaId());
        update.setHallId(dto.getHallId());
        update.setStartTime(dto.getStartTime());
        update.setEndTime(endTime);
        update.setPrice(dto.getPrice());
        update.setScheduleType(dto.getScheduleType() == null ? 1 : dto.getScheduleType());
        update.setLanguageVersion(dto.getLanguageVersion());
        update.setRefundable(dto.getRefundable() == null ? 1 : dto.getRefundable());
        update.setChangeable(dto.getChangeable() == null ? 1 : dto.getChangeable());
        update.setSaleStatus(dto.getSaleStatus() == null ? existing.getSaleStatus() : dto.getSaleStatus());
        scheduleMapper.updateById(update);

        if (hallChanged) {
            scheduleSeatMapper.deleteByScheduleId(id);
            int seats = scheduleSeatMapper.initSeatsForSchedule(id, dto.getHallId());
            if (seats <= 0) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "目标影厅尚未配置座位，无法切换");
            }
        }
        return getImpact(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AdminScheduleVO updateStatus(Long id, ScheduleStatusDTO dto) {
        Schedule existing = requireSchedule(id);
        if (dto.getSaleStatus() != null) {
            if (Integer.valueOf(ScheduleStatusEnum.CANCELLED.getCode()).equals(existing.getStatus())) {
                throw new BusinessException(ResultCode.CONFLICT, "已取消的场次不能调整售票状态");
            }
            if (dto.getSaleStatus() == 3) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "售罄状态由余票自动决定，请使用停售（saleStatus=2）");
            }
            Schedule update = new Schedule();
            update.setId(id);
            update.setSaleStatus(dto.getSaleStatus());
            scheduleMapper.updateById(update);
            return getImpact(id);
        }
        if (dto.getStatus() != null) {
            if (dto.getStatus() != ScheduleStatusEnum.CANCELLED.getCode()) {
                throw new BusinessException(ResultCode.BAD_REQUEST,
                        "仅支持取消场次（status=4）；开场/结束状态由系统定时任务自动更新，恢复售票请使用 saleStatus");
            }
            if (Integer.valueOf(ScheduleStatusEnum.CANCELLED.getCode()).equals(existing.getStatus())) {
                throw new BusinessException(ResultCode.CONFLICT, "场次已取消");
            }
            checkProtected(id);
            Schedule update = new Schedule();
            update.setId(id);
            update.setStatus(ScheduleStatusEnum.CANCELLED.getCode());
            update.setSaleStatus(2);
            scheduleMapper.updateById(update);
            return getImpact(id);
        }
        throw new BusinessException(ResultCode.BAD_REQUEST, "请指定 saleStatus 或 status");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteSchedule(Long id) {
        requireSchedule(id);
        checkProtected(id);
        // 已确认无任何订单与占用座位，物理删除生成的座位状态行避免唯一键残留，再逻辑删除场次
        scheduleSeatMapper.deleteByScheduleId(id);
        scheduleMapper.deleteById(id);
    }

    private Schedule requireSchedule(Long id) {
        Schedule schedule = scheduleMapper.selectById(id);
        if (schedule == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "场次不存在");
        }
        return schedule;
    }

    private Movie validateReferences(Long movieId, Long cinemaId, Long hallId) {
        Movie movie = movieMapper.selectById(movieId);
        if (movie == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "电影不存在");
        }
        Cinema cinema = cinemaMapper.selectById(cinemaId);
        if (cinema == null || !Integer.valueOf(1).equals(cinema.getStatus())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "影院不存在或已停业");
        }
        Hall hall = hallMapper.selectById(hallId);
        if (hall == null || !Integer.valueOf(1).equals(hall.getStatus())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "影厅不存在或已停用");
        }
        if (!cinemaId.equals(hall.getCinemaId())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "影厅不属于所选影院");
        }
        return movie;
    }

    private LocalDateTime resolveEndTime(ScheduleSaveDTO dto, Movie movie) {
        LocalDateTime start = dto.getStartTime();
        LocalDateTime end = dto.getEndTime();
        if (end == null) {
            int duration = movie.getDuration() == null || movie.getDuration() <= 0 ? 120 : movie.getDuration();
            end = start.plusMinutes(duration + 15L);
        }
        if (!end.isAfter(start)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "结束时间必须晚于开场时间");
        }
        return end;
    }

    private void checkConflict(Long hallId, LocalDateTime start, LocalDateTime end, Long excludeId) {
        Long count = scheduleMapper.countOverlap(hallId, start, end, excludeId);
        if (count != null && count > 0) {
            throw new BusinessException(ResultCode.CONFLICT, "该影厅在此时间段已有排片，请调整时间或影厅");
        }
    }

    private void checkProtected(Long scheduleId) {
        Long orderCount = scheduleMapper.countRelevantOrders(scheduleId);
        Long occupied = scheduleMapper.countOccupiedSeats(scheduleId);
        long orders = orderCount == null ? 0 : orderCount;
        long seats = occupied == null ? 0 : occupied;
        if (orders > 0 || seats > 0) {
            StringBuilder msg = new StringBuilder("该场次已有");
            if (orders > 0) msg.append(orders).append(" 笔未取消订单");
            if (orders > 0 && seats > 0) msg.append("、");
            if (seats > 0) msg.append(seats).append(" 个已锁定/售出/退票座位");
            msg.append("，禁止修改核心信息、取消或删除；可使用「停售」下架");
            throw new BusinessException(ResultCode.CONFLICT, msg.toString());
        }
    }

    private void fillEditable(AdminScheduleVO vo) {
        long orders = vo.getOrderCount() == null ? 0 : vo.getOrderCount();
        long occupied = vo.getOccupiedSeats() == null ? 0 : vo.getOccupiedSeats();
        boolean editable = orders == 0 && occupied == 0;
        vo.setCoreEditable(editable);
        vo.setCoreLockReason(editable ? null
                : "已有 " + orders + " 笔未取消订单、" + occupied + " 个占用座位，核心字段锁定；票价与场次属性仍可调整");
    }
}
