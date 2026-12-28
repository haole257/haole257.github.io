package com.movie.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.movie.common.PageResult;
import com.movie.dto.CinemaSaveDTO;
import com.movie.dto.HallSaveDTO;
import com.movie.entity.Cinema;
import com.movie.entity.Hall;
import com.movie.entity.Seat;
import com.movie.enums.ResultCode;
import com.movie.exception.BusinessException;
import com.movie.mapper.CinemaMapper;
import com.movie.mapper.HallMapper;
import com.movie.mapper.SeatMapper;
import com.movie.query.CinemaQuery;
import com.movie.query.HallQuery;
import com.movie.service.AdminCinemaService;
import com.movie.vo.AdminCinemaVO;
import com.movie.vo.AdminHallVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 管理端影院与影厅服务实现
 *
 * 三条核心保护：
 * 1) 影院逻辑删除前检查影厅与排片；
 * 2) 影厅已生成座位或存在排片时锁定结构字段（cinemaId / rowCount / columnCount），
 *    避免座位矩阵与 schedule_seat 规模错位导致已售座位异常；
 * 3) hall 的唯一键 uk_cinema_hall_name 不含 deleted，零引用影厅采用物理删除以支持同名重建。
 * 新增影厅在同事务内生成 seat 矩阵，保证 M6 排片的 initSeatsForSchedule 有数据可用。
 */
@Service
@RequiredArgsConstructor
public class AdminCinemaServiceImpl implements AdminCinemaService {

    /** 与 schema.sql / 种子数据对齐的影厅类型字典 */
    private static final List<String> HALL_TYPES =
            List.of("普通厅", "IMAX厅", "VIP厅", "激光厅", "杜比厅", "亲子厅");

    /** 单个影厅座位上限，避免批量插入与座位图渲染过载 */
    private static final int MAX_SEATS_PER_HALL = 500;

    private final CinemaMapper cinemaMapper;
    private final HallMapper hallMapper;
    private final SeatMapper seatMapper;

    @Override
    public PageResult<AdminCinemaVO> pageCinemas(CinemaQuery query) {
        String sortBy = query.getSortBy();
        if (!Set.of("id", "name", "createTime").contains(sortBy)) {
            sortBy = "id";
        }
        IPage<AdminCinemaVO> page = new Page<>(query.getPageNum(), query.getPageSize());
        List<AdminCinemaVO> rows = cinemaMapper.pageAdminCinemas(
                page, query.getName(), query.getStatus(), sortBy, query.isAscending());
        rows.forEach(this::fillCinemaFlags);
        return PageResult.of(rows, page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Override
    public Map<String, Object> getOptions() {
        Map<String, Object> options = new LinkedHashMap<>();
        options.put("cinemas", cinemaMapper.selectList(Wrappers.<Cinema>lambdaQuery()
                .orderByAsc(Cinema::getId)));
        options.put("hallTypes", HALL_TYPES);
        options.put("cinemaStatusOptions", List.of(
                Map.of("value", 1, "label", "营业中"),
                Map.of("value", 0, "label", "停业")));
        options.put("hallStatusOptions", List.of(
                Map.of("value", 1, "label", "启用"),
                Map.of("value", 0, "label", "停用")));
        return options;
    }

    @Override
    public AdminCinemaVO getCinemaDetail(Long id) {
        return getCinemaVO(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AdminCinemaVO createCinema(CinemaSaveDTO dto) {
        Cinema cinema = new Cinema();
        applyCinema(cinema, dto);
        cinemaMapper.insert(cinema);
        return getCinemaVO(cinema.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AdminCinemaVO updateCinema(Long id, CinemaSaveDTO dto) {
        requireCinema(id);
        Cinema update = new Cinema();
        update.setId(id);
        applyCinema(update, dto);
        cinemaMapper.updateById(update);
        return getCinemaVO(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AdminCinemaVO updateCinemaStatus(Long id, Integer status) {
        requireCinema(id);
        if (!Integer.valueOf(0).equals(status) && !Integer.valueOf(1).equals(status)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "影院状态不合法（0-停业，1-营业）");
        }
        Cinema update = new Cinema();
        update.setId(id);
        update.setStatus(status);
        cinemaMapper.updateById(update);
        return getCinemaVO(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteCinema(Long id) {
        AdminCinemaVO vo = getCinemaVO(id);
        if (Boolean.FALSE.equals(vo.getDeletable())) {
            throw new BusinessException(ResultCode.CONFLICT, vo.getDeleteLockReason());
        }
        cinemaMapper.deleteById(id);
    }

    @Override
    public PageResult<AdminHallVO> pageHalls(HallQuery query) {
        String sortBy = query.getSortBy();
        if (!Set.of("id", "name", "seatCount", "createTime").contains(sortBy)) {
            sortBy = "id";
        }
        IPage<AdminHallVO> page = new Page<>(query.getPageNum(), query.getPageSize());
        List<AdminHallVO> rows = hallMapper.pageAdminHalls(page,
                query.getCinemaId(), query.getName(), query.getStatus(), query.getSeatType(),
                sortBy, query.isAscending());
        rows.forEach(this::fillHallFlags);
        return PageResult.of(rows, page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Override
    public AdminHallVO getHallDetail(Long id) {
        AdminHallVO vo = getHallVO(id);
        vo.setSeats(seatMapper.selectMatrix(id));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AdminHallVO createHall(HallSaveDTO dto) {
        requireCinema(dto.getCinemaId());
        checkHallName(dto.getCinemaId(), dto.getName(), null);
        validateCapacity(dto);

        Hall hall = new Hall();
        hall.setCinemaId(dto.getCinemaId());
        hall.setName(dto.getName());
        hall.setRowCount(dto.getRowCount());
        hall.setColumnCount(dto.getColumnCount());
        hall.setSeatType(dto.getSeatType());
        hall.setStatus(dto.getStatus());
        hallMapper.insert(hall);

        generateSeats(hall.getId(), dto);
        return getHallVO(hall.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AdminHallVO updateHall(Long id, HallSaveDTO dto) {
        Hall existing = requireHall(id);
        AdminHallVO current = getHallVO(id);
        boolean locked = Boolean.TRUE.equals(current.getStructureLocked());

        if (locked && (!Objects.equals(dto.getCinemaId(), existing.getCinemaId())
                || !Objects.equals(dto.getRowCount(), existing.getRowCount())
                || !Objects.equals(dto.getColumnCount(), existing.getColumnCount()))) {
            throw new BusinessException(ResultCode.CONFLICT,
                    "该影厅已生成座位或存在排片，所属影院、排数与每排座位数不可修改；如需调整请新建影厅");
        }
        requireCinema(dto.getCinemaId());
        checkHallName(dto.getCinemaId(), dto.getName(), id);
        if (!locked) {
            validateCapacity(dto);
        }

        Hall update = new Hall();
        update.setId(id);
        update.setName(dto.getName());
        update.setSeatType(dto.getSeatType());
        update.setStatus(dto.getStatus());
        if (!locked) {
            update.setCinemaId(dto.getCinemaId());
            update.setRowCount(dto.getRowCount());
            update.setColumnCount(dto.getColumnCount());
        }
        hallMapper.updateById(update);
        return getHallVO(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AdminHallVO updateHallStatus(Long id, Integer status) {
        requireHall(id);
        if (!Integer.valueOf(0).equals(status) && !Integer.valueOf(1).equals(status)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "影厅状态不合法（0-停用，1-启用）");
        }
        Hall update = new Hall();
        update.setId(id);
        update.setStatus(status);
        hallMapper.updateById(update);
        return getHallVO(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteHall(Long id) {
        AdminHallVO vo = getHallVO(id);
        if (Boolean.FALSE.equals(vo.getDeletable())) {
            throw new BusinessException(ResultCode.CONFLICT, vo.getDeleteLockReason());
        }
        // 从属座位随影厅一并物理清理；此时已确保无场次与场次座位引用
        seatMapper.physicalDeleteByHall(id);
        hallMapper.physicalDeleteById(id);
    }

    // ------------------------------------------------------------------ 私有方法

    /** 新增影厅时同事务生成座位矩阵，编码规则与 data.sql 一致：A01、A02… */
    private void generateSeats(Long hallId, HallSaveDTO dto) {
        List<Seat> seats = new ArrayList<>(dto.getRowCount() * dto.getColumnCount());
        boolean vip = "VIP厅".equals(dto.getSeatType());
        for (int row = 1; row <= dto.getRowCount(); row++) {
            char rowLetter = (char) ('A' + row - 1);
            for (int col = 1; col <= dto.getColumnCount(); col++) {
                Seat seat = new Seat();
                seat.setHallId(hallId);
                seat.setRowNo(row);
                seat.setColumnNo(col);
                seat.setSeatCode(rowLetter + String.format("%02d", col));
                seat.setSeatType(vip && row <= 2 ? 2 : 0);
                seat.setStatus(0);
                seats.add(seat);
            }
        }
        seatMapper.batchInsertSeats(seats);
    }

    private void validateCapacity(HallSaveDTO dto) {
        long total = (long) dto.getRowCount() * dto.getColumnCount();
        if (total > MAX_SEATS_PER_HALL) {
            throw new BusinessException(ResultCode.BAD_REQUEST,
                    "单个影厅座位数不能超过 " + MAX_SEATS_PER_HALL + " 个，请调整排数或每排座位数");
        }
    }

    private void checkHallName(Long cinemaId, String name, Long excludeId) {
        Long count = hallMapper.selectCount(Wrappers.<Hall>lambdaQuery()
                .eq(Hall::getCinemaId, cinemaId)
                .eq(Hall::getName, name)
                .ne(excludeId != null, Hall::getId, excludeId));
        if (count != null && count > 0) {
            throw new BusinessException(ResultCode.CONFLICT, "同一影院下已存在同名影厅");
        }
    }

    private Cinema requireCinema(Long id) {
        Cinema cinema = cinemaMapper.selectById(id);
        if (cinema == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "所属影院不存在");
        }
        return cinema;
    }

    private Hall requireHall(Long id) {
        Hall hall = hallMapper.selectById(id);
        if (hall == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "影厅不存在");
        }
        return hall;
    }

    private AdminCinemaVO getCinemaVO(Long id) {
        AdminCinemaVO vo = cinemaMapper.selectAdminCinemaById(id);
        if (vo == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "影院不存在");
        }
        fillCinemaFlags(vo);
        return vo;
    }

    private AdminHallVO getHallVO(Long id) {
        AdminHallVO vo = hallMapper.selectAdminHallById(id);
        if (vo == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "影厅不存在");
        }
        fillHallFlags(vo);
        return vo;
    }

    private void fillCinemaFlags(AdminCinemaVO vo) {
        long halls = nvl(vo.getHallCount());
        long schedules = nvl(vo.getScheduleCount());
        boolean deletable = halls == 0 && schedules == 0;
        vo.setDeletable(deletable);
        if (deletable) {
            vo.setDeleteLockReason(null);
            return;
        }
        StringBuilder reason = new StringBuilder("该影院仍有");
        if (halls > 0) reason.append(" ").append(halls).append(" 个影厅");
        if (schedules > 0) reason.append(reason.length() > 5 ? "、" : " ").append(schedules).append(" 个排片场次");
        reason.append("，禁止删除");
        vo.setDeleteLockReason(reason.toString());
    }

    private void fillHallFlags(AdminHallVO vo) {
        long seats = nvl(vo.getSeatCount());
        long schedules = nvl(vo.getScheduleCount());
        long scheduleSeats = nvl(vo.getScheduleSeatCount());
        // 已生成座位或存在排片即锁定结构字段，防止座位矩阵与场次座位错位
        vo.setStructureLocked(seats > 0 || schedules > 0 || scheduleSeats > 0);
        // 删除只受场次与场次座位保护，从属 seat 行随影厅一并清理
        boolean deletable = schedules == 0 && scheduleSeats == 0;
        vo.setDeletable(deletable);
        if (deletable) {
            vo.setDeleteLockReason(null);
            return;
        }
        StringBuilder reason = new StringBuilder("该影厅仍有");
        if (schedules > 0) reason.append(" ").append(schedules).append(" 个排片场次");
        if (scheduleSeats > 0) reason.append(reason.length() > 5 ? "、" : " ").append(scheduleSeats).append(" 条场次座位");
        reason.append("，禁止删除");
        vo.setDeleteLockReason(reason.toString());
    }

    private void applyCinema(Cinema cinema, CinemaSaveDTO dto) {
        cinema.setName(dto.getName());
        cinema.setAddress(dto.getAddress());
        cinema.setPhone(dto.getPhone());
        cinema.setLongitude(dto.getLongitude());
        cinema.setLatitude(dto.getLatitude());
        cinema.setStatus(dto.getStatus());
    }

    private long nvl(Long value) {
        return value == null ? 0 : value;
    }
}
