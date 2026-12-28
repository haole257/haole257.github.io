package com.movie.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.movie.common.PageResult;
import com.movie.dto.SeatBatchDTO;
import com.movie.dto.SeatStatusDTO;
import com.movie.entity.Cinema;
import com.movie.entity.Hall;
import com.movie.entity.Seat;
import com.movie.enums.ResultCode;
import com.movie.exception.BusinessException;
import com.movie.mapper.CinemaMapper;
import com.movie.mapper.HallMapper;
import com.movie.mapper.SeatMapper;
import com.movie.query.HallQuery;
import com.movie.service.AdminSeatService;
import com.movie.vo.AdminHallVO;
import com.movie.vo.SeatHallVO;
import com.movie.vo.SeatMatrixVO;
import com.movie.vo.SeatRowVO;
import com.movie.vo.SeatStatsVO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 管理端座位管理实现（A3）
 *
 * 数据一致性三条底线：
 * 1) 模板状态仅 0↔4，禁止写入 1/2/3 运行时状态；
 * 2) 向 schedule_seat 同步时仅触碰未开场、售票中、未锁座、无订单的空闲座位；
 * 3) 矩阵重置必须零 schedule / schedule_seat / order_item 引用，防止 INNER JOIN 缺行。
 */
@Service
@RequiredArgsConstructor
public class AdminSeatServiceImpl implements AdminSeatService {

    /** 与 A2 一致的容量上限 */
    private static final int MAX_SEATS_PER_HALL = 500;

    private final CinemaMapper cinemaMapper;
    private final HallMapper hallMapper;
    private final SeatMapper seatMapper;

    @Override
    public Map<String, Object> getOptions() {
        Map<String, Object> options = new LinkedHashMap<>();
        options.put("cinemas", cinemaMapper.selectList(Wrappers.<Cinema>lambdaQuery()
                .eq(Cinema::getStatus, 1)
                .orderByAsc(Cinema::getId)));
        List<AdminHallVO> halls = hallMapper.pageAdminHalls(
                new Page<>(1, 500), null, null, 1, null, "id", true);
        options.put("halls", halls);
        options.put("seatStatusOptions", List.of(
                Map.of("value", 0, "label", "可选"),
                Map.of("value", 4, "label", "维修不可售")));
        options.put("seatTypeOptions", List.of(
                Map.of("value", 0, "label", "普通座"),
                Map.of("value", 1, "label", "情侣座"),
                Map.of("value", 2, "label", "VIP座")));
        return options;
    }

    @Override
    public PageResult<SeatHallVO> pageSeatHalls(HallQuery query) {
        String sortBy = query.getSortBy();
        if (!Set.of("id", "name", "seatCount", "createTime").contains(sortBy)) {
            sortBy = "id";
        }
        IPage<AdminHallVO> page = new Page<>(query.getPageNum(), query.getPageSize());
        List<AdminHallVO> rows = hallMapper.pageAdminHalls(page,
                query.getCinemaId(), query.getName(), query.getStatus(), query.getSeatType(),
                sortBy, query.isAscending());
        List<SeatHallVO> result = new ArrayList<>(rows.size());
        for (AdminHallVO row : rows) {
            SeatHallVO vo = new SeatHallVO();
            BeanUtils.copyProperties(row, vo);
            fillSeatHallFlags(vo);
            result.add(vo);
        }
        return PageResult.of(result, page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Override
    public SeatStatsVO getSummary(Long hallId) {
        requireHall(hallId);
        SeatStatsVO stats = getStats(hallId);
        stats.setAffectedScheduleCount(nvl(seatMapper.countAffectedSchedules(hallId, null)));
        return stats;
    }

    @Override
    public SeatMatrixVO getMatrix(Long hallId) {
        AdminHallVO hall = getHallVO(hallId);
        SeatMatrixVO vo = new SeatMatrixVO();
        vo.setHallId(hallId);
        vo.setCinemaName(hall.getCinemaName());
        vo.setHallName(hall.getName());
        vo.setRowCount(hall.getRowCount());
        vo.setColumnCount(hall.getColumnCount());
        vo.setSeatType(hall.getSeatType());
        vo.setStructureLocked(Boolean.TRUE.equals(hall.getStructureLocked()));
        vo.setStats(getStats(hallId));

        Map<Integer, SeatRowVO> rowMap = new LinkedHashMap<>();
        for (Seat seat : seatMapper.selectMatrix(hallId)) {
            int rowNo = seat.getRowNo() == null ? 1 : seat.getRowNo();
            SeatRowVO row = rowMap.computeIfAbsent(rowNo, key -> {
                SeatRowVO created = new SeatRowVO();
                created.setRowNo(key);
                created.setRowLabel(rowLabel(key));
                return created;
            });
            row.getSeats().add(seat);
        }
        vo.setRows(new ArrayList<>(rowMap.values()));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SeatMatrixVO generateMatrix(Long hallId) {
        Hall hall = requireHall(hallId);
        long seatCount = nvl(seatMapper.countByHall(hallId));
        if (seatCount > 0) {
            throw new BusinessException(ResultCode.CONFLICT,
                    "该影厅已有 " + seatCount + " 个座位，无需补生成；如需重建请先使用重置矩阵");
        }
        generateSeats(hall);
        return getMatrix(hallId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SeatMatrixVO resetMatrix(Long hallId) {
        Hall hall = requireHall(hallId);
        long schedules = nvl(hallMapper.countSchedules(hallId));
        long scheduleSeats = nvl(seatMapper.countScheduleSeatRefs(hallId));
        long orderItems = nvl(seatMapper.countOrderItemRefs(hallId));
        if (schedules > 0 || scheduleSeats > 0 || orderItems > 0) {
            throw new BusinessException(ResultCode.CONFLICT,
                    "该影厅存在 " + schedules + " 个排片、" + scheduleSeats + " 条场次座位、"
                            + orderItems + " 条订单明细引用，禁止重置座位矩阵");
        }
        validateCapacity(hall);
        // 物理清理以绕开 uk_hall_row_column，随后按 hall 现有结构同事务重建
        seatMapper.physicalDeleteByHall(hallId);
        generateSeats(hall);
        return getMatrix(hallId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> patchSeatStatus(Long seatId, SeatStatusDTO dto) {
        Seat seat = requireSeat(seatId);
        int status = requireTemplateStatus(dto.getStatus());
        int updated = seatMapper.updateStatusByIds(List.of(seatId), status);
        int synced = Boolean.FALSE.equals(dto.getSyncSchedule())
                ? 0
                : seatMapper.syncScheduleSeatStatus(seat.getHallId(), List.of(seatId), status);
        return buildStatusResult(seat.getHallId(), updated, synced);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> patchSeatsStatusBatch(SeatBatchDTO dto) {
        List<Long> seatIds = resolveSeatIds(dto);
        int status = requireTemplateStatus(dto.getStatus());
        int updated = seatMapper.updateStatusByIds(seatIds, status);
        int synced = Boolean.FALSE.equals(dto.getSyncSchedule())
                ? 0
                : seatMapper.syncScheduleSeatStatus(dto.getHallId(), seatIds, status);
        return buildStatusResult(dto.getHallId(), updated, synced);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> patchSeatType(Long seatId, Integer seatType) {
        Seat seat = requireSeat(seatId);
        requireSeatType(seatType);
        int updated = seatMapper.updateTypeByIds(List.of(seatId), seatType);
        return buildTypeResult(seat.getHallId(), updated);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> patchSeatsTypeBatch(SeatBatchDTO dto) {
        List<Long> seatIds = resolveSeatIds(dto);
        requireSeatType(dto.getSeatType());
        int updated = seatMapper.updateTypeByIds(seatIds, dto.getSeatType());
        return buildTypeResult(dto.getHallId(), updated);
    }

    @Override
    public Map<String, Object> getSyncPreview(Long hallId, List<Long> seatIds) {
        requireHall(hallId);
        List<Long> targetIds = normalizeSeatIds(hallId, seatIds);
        Map<String, Object> preview = new LinkedHashMap<>();
        preview.put("hallId", hallId);
        preview.put("selectedSeatCount", targetIds == null ? nvl(seatMapper.countByHall(hallId)) : targetIds.size());
        preview.put("affectedScheduleCount", nvl(seatMapper.countAffectedSchedules(hallId, targetIds)));
        preview.put("affectedSeatCount", nvl(seatMapper.countSyncableSeats(hallId, targetIds)));
        return preview;
    }

    // ------------------------------------------------------------------ 私有方法

    private void fillSeatHallFlags(SeatHallVO vo) {
        SeatStatsVO stats = getStats(vo.getId());
        vo.setRepairCount(nvl(stats.getRepair()));
        long expected = (long) nvl(vo.getRowCount()) * nvl(vo.getColumnCount());
        vo.setMatrixComplete(expected > 0 && nvl(vo.getSeatCount()) == expected);
        long schedules = nvl(vo.getScheduleCount());
        long scheduleSeats = nvl(vo.getScheduleSeatCount());
        long orderItems = nvl(seatMapper.countOrderItemRefs(vo.getId()));
        if (schedules == 0 && scheduleSeats == 0 && orderItems == 0) {
            vo.setResetLockReason(null);
            return;
        }
        StringBuilder reason = new StringBuilder("该影厅存在");
        if (schedules > 0) reason.append(" ").append(schedules).append(" 个排片");
        if (scheduleSeats > 0) reason.append(reason.length() > 4 ? "、" : " ").append(scheduleSeats).append(" 条场次座位");
        if (orderItems > 0) reason.append(reason.length() > 4 ? "、" : " ").append(orderItems).append(" 条订单明细");
        vo.setResetLockReason(reason.append("，禁止重置矩阵").toString());
    }

    private SeatStatsVO getStats(Long hallId) {
        SeatStatsVO stats = seatMapper.selectSeatStats(hallId);
        return stats == null ? new SeatStatsVO() : stats;
    }

    private Map<String, Object> buildStatusResult(Long hallId, int updated, int synced) {
        SeatStatsVO stats = getStats(hallId);
        stats.setAffectedScheduleCount(nvl(seatMapper.countAffectedSchedules(hallId, null)));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("updatedCount", updated);
        result.put("syncedCount", synced);
        result.put("stats", stats);
        return result;
    }

    private Map<String, Object> buildTypeResult(Long hallId, int updated) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("updatedCount", updated);
        result.put("stats", getStats(hallId));
        return result;
    }

    /** 按选择范围解析目标座位 ID，并校验全部属于当前影厅 */
    private List<Long> resolveSeatIds(SeatBatchDTO dto) {
        List<Seat> matrix = seatMapper.selectMatrix(dto.getHallId());
        Set<Long> hallSeatIds = matrix.stream().map(Seat::getId).collect(Collectors.toSet());
        List<Long> target;
        if (dto.getSeatIds() != null && !dto.getSeatIds().isEmpty()) {
            List<Long> unique = new ArrayList<>(new LinkedHashSet<>(dto.getSeatIds()));
            if (!hallSeatIds.containsAll(unique)) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "所选座位中存在不属于该影厅的座位");
            }
            target = unique;
        } else if (dto.getRowNo() != null) {
            target = matrix.stream()
                    .filter(s -> Objects.equals(dto.getRowNo(), s.getRowNo()))
                    .map(Seat::getId)
                    .collect(Collectors.toList());
        } else {
            target = matrix.stream()
                    .filter(s -> Objects.equals(dto.getTypeScope(), s.getSeatType()))
                    .map(Seat::getId)
                    .collect(Collectors.toList());
        }
        if (target.isEmpty()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "选择范围内没有可操作的座位");
        }
        return target;
    }

    private List<Long> normalizeSeatIds(Long hallId, List<Long> seatIds) {
        if (seatIds == null || seatIds.isEmpty()) {
            return null;
        }
        List<Long> unique = new ArrayList<>(new LinkedHashSet<>(seatIds));
        Set<Long> hallSeatIds = seatMapper.selectMatrix(hallId).stream()
                .map(Seat::getId)
                .collect(Collectors.toSet());
        if (!hallSeatIds.containsAll(unique)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "所选座位中存在不属于该影厅的座位");
        }
        return unique;
    }

    /** 影厅新增座位矩阵时生成，编码规则与 data.sql / A2 完全一致 */
    private void generateSeats(Hall hall) {
        int rowCount = hall.getRowCount() == null ? 0 : hall.getRowCount();
        int columnCount = hall.getColumnCount() == null ? 0 : hall.getColumnCount();
        if (rowCount < 1 || rowCount > 26 || columnCount < 1 || columnCount > 30) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "影厅结构异常，无法生成座位矩阵");
        }
        boolean vip = "VIP厅".equals(hall.getSeatType());
        List<Seat> seats = new ArrayList<>(rowCount * columnCount);
        for (int row = 1; row <= rowCount; row++) {
            char rowLetter = (char) ('A' + row - 1);
            for (int col = 1; col <= columnCount; col++) {
                Seat seat = new Seat();
                seat.setHallId(hall.getId());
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

    private void validateCapacity(Hall hall) {
        long total = (long) nvl(hall.getRowCount()) * nvl(hall.getColumnCount());
        if (total > MAX_SEATS_PER_HALL) {
            throw new BusinessException(ResultCode.BAD_REQUEST,
                    "单个影厅座位数不能超过 " + MAX_SEATS_PER_HALL + " 个");
        }
    }

    private int requireTemplateStatus(Integer status) {
        if (!Integer.valueOf(0).equals(status) && !Integer.valueOf(4).equals(status)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "座位模板状态仅允许 0-可选 或 4-维修不可售");
        }
        return status;
    }

    private void requireSeatType(Integer seatType) {
        if (seatType == null || !List.of(0, 1, 2).contains(seatType)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "座位类型不合法（0-普通，1-情侣，2-VIP）");
        }
    }

    private Hall requireHall(Long hallId) {
        Hall hall = hallMapper.selectById(hallId);
        if (hall == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "影厅不存在");
        }
        return hall;
    }

    private AdminHallVO getHallVO(Long hallId) {
        AdminHallVO vo = hallMapper.selectAdminHallById(hallId);
        if (vo == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "影厅不存在");
        }
        return vo;
    }

    private Seat requireSeat(Long seatId) {
        Seat seat = seatMapper.selectById(seatId);
        if (seat == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "座位不存在");
        }
        return seat;
    }

    private String rowLabel(int rowNo) {
        return rowNo >= 1 && rowNo <= 26 ? String.valueOf((char) ('A' + rowNo - 1)) : "R" + rowNo;
    }

    private long nvl(Number value) {
        return value == null ? 0 : value.longValue();
    }
}
