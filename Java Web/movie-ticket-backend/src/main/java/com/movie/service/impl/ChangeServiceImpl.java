package com.movie.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.movie.common.PageResult;
import com.movie.dto.ChangeApplyDTO;
import com.movie.entity.OrderItem;
import com.movie.entity.Orders;
import com.movie.entity.Schedule;
import com.movie.entity.ScheduleChange;
import com.movie.enums.ResultCode;
import com.movie.exception.BusinessException;
import com.movie.mapper.ChangeMapper;
import com.movie.mapper.OrderItemMapper;
import com.movie.mapper.OrdersMapper;
import com.movie.mapper.ScheduleMapper;
import com.movie.service.ChangeService;
import com.movie.service.SystemConfigService;
import com.movie.utils.BusinessNoGenerator;
import com.movie.utils.SecurityUtils;
import com.movie.vo.ChangeVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 订单改签服务实现
 *
 * 同事务内完成：释放旧场次座位 → CAS 占用新场次座位 → 更新订单明细与电子票 →
 * 更新订单场次与改签次数 → 写 schedule_change 记录。
 * 票价差额不自动改动支付流水，由管理端在「改签记录」中确认结算，保证资金账可追溯。
 */
@Service
@RequiredArgsConstructor
public class ChangeServiceImpl implements ChangeService {

    private final ChangeMapper changeMapper;
    private final OrdersMapper ordersMapper;
    private final OrderItemMapper orderItemMapper;
    private final ScheduleMapper scheduleMapper;
    private final SystemConfigService systemConfigService;

    @Override
    public List<Map<String, Object>> getChangeableSchedules(String orderNo) {
        Orders order = requireOrder(orderNo, SecurityUtils.getUserId());
        Schedule oldSchedule = scheduleMapper.selectById(order.getScheduleId());
        if (oldSchedule == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "原场次不存在");
        }
        int seatCount = loadOrderItems(order.getId()).size();
        int hours = systemConfigService.getInt("order.change.hours.before", 2);
        LocalDateTime earliest = LocalDateTime.now().plusHours(hours);
        List<Map<String, Object>> all = changeMapper.selectChangeableSchedules(
                oldSchedule.getMovieId(), oldSchedule.getId(), seatCount);
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> row : all) {
            LocalDateTime start = (LocalDateTime) row.get("startTime");
            if (start != null && !start.isBefore(earliest)) {
                result.add(row);
            }
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ChangeVO applyChange(ChangeApplyDTO dto) {
        Long userId = SecurityUtils.getUserId();
        Orders order = requireOrder(dto.getOrderNo(), userId);
        Schedule oldSchedule = scheduleMapper.selectById(order.getScheduleId());
        Schedule newSchedule = scheduleMapper.selectById(dto.getNewScheduleId());
        if (oldSchedule == null || newSchedule == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "场次不存在");
        }
        if (!oldSchedule.getMovieId().equals(newSchedule.getMovieId())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "仅支持改签至同一部电影的其他场次");
        }
        if (!Integer.valueOf(1).equals(newSchedule.getStatus())
                || newSchedule.getStartTime().isBefore(LocalDateTime.now())) {
            throw new BusinessException(ResultCode.SCHEDULE_NOT_SELLABLE, "目标场次已开场或停止售票");
        }
        int hours = systemConfigService.getInt("order.change.hours.before", 2);
        if (Duration.between(LocalDateTime.now(), oldSchedule.getStartTime()).toMinutes() < hours * 60L) {
            throw new BusinessException(ResultCode.REFUND_NOT_ALLOWED,
                    "距原场次开场不足 " + hours + " 小时，无法改签");
        }
        if (Duration.between(LocalDateTime.now(), newSchedule.getStartTime()).toMinutes() < hours * 60L) {
            throw new BusinessException(ResultCode.BAD_REQUEST,
                    "目标场次距开场不足 " + hours + " 小时，无法改签");
        }

        List<OrderItem> items = loadOrderItems(order.getId());
        if (items.isEmpty()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "订单没有有效座位明细，无法改签");
        }
        int seatCount = items.size();
        List<Map<String, Object>> candidates = changeMapper.selectAvailableSeats(
                newSchedule.getId(), dto.getNewSeatIds(), seatCount);
        if (candidates.size() != seatCount) {
            throw new BusinessException(ResultCode.SEAT_NOT_AVAILABLE,
                    "目标场次可用座位不足或所选座位不可售，请重新选择");
        }

        BigDecimal oldAmount = oldSchedule.getPrice().multiply(BigDecimal.valueOf(seatCount));
        BigDecimal newAmount = newSchedule.getPrice().multiply(BigDecimal.valueOf(seatCount));
        BigDecimal diffAmount = newAmount.subtract(oldAmount);
        int changeType = diffAmount.compareTo(BigDecimal.ZERO) == 0 ? 1
                : (diffAmount.compareTo(BigDecimal.ZERO) > 0 ? 2 : 3);
        int payStatus = changeType == 1 ? 1 : 0;

        // 1. 释放旧场次座位
        int released = changeMapper.releaseSeats(order.getId(), oldSchedule.getId());
        if (released != seatCount) {
            throw new BusinessException(ResultCode.CONFLICT, "原场次座位状态已变化，请刷新后重试");
        }
        // 2. CAS 占用新场次座位
        List<Long> newSeatIds = new ArrayList<>();
        for (int i = 0; i < seatCount; i++) {
            Map<String, Object> target = candidates.get(i);
            Long scheduleSeatId = ((Number) target.get("scheduleSeatId")).longValue();
            Long seatId = ((Number) target.get("seatId")).longValue();
            int rows = changeMapper.occupySeat(scheduleSeatId, order.getId(), newSchedule.getId());
            if (rows != 1) {
                throw new BusinessException(ResultCode.SEAT_NOT_AVAILABLE, "目标座位已被占用，请重新选择");
            }
            newSeatIds.add(seatId);
            // 3. 同步订单明细与电子票
            String seatCode = String.valueOf(target.get("seatCode"));
            changeMapper.updateOrderItem(items.get(i).getId(), newSchedule.getId(), seatId, seatCode);
            changeMapper.updateTicket(items.get(i).getId(), newSchedule.getId(), seatId, seatCode);
        }
        // 4. 更新订单场次与改签次数
        int newChangeCount = nvlInt(order.getChangeCount()) + 1;
        changeMapper.updateOrderSchedule(order.getId(), newSchedule.getId(), newAmount);
        Orders orderUpdate = new Orders();
        orderUpdate.setId(order.getId());
        orderUpdate.setChangeCount(newChangeCount);
        ordersMapper.updateById(orderUpdate);

        // 5. 写改签记录
        ScheduleChange change = new ScheduleChange();
        change.setChangeNo(BusinessNoGenerator.generate("CHG"));
        change.setOrderNo(order.getOrderNo());
        change.setUserId(userId);
        change.setOldScheduleId(oldSchedule.getId());
        change.setNewScheduleId(newSchedule.getId());
        change.setOldSeatIds(joinIds(items.stream().map(OrderItem::getSeatId).toList()));
        change.setNewSeatIds(joinIds(newSeatIds));
        change.setOldAmount(oldAmount);
        change.setNewAmount(newAmount);
        change.setDiffAmount(diffAmount);
        change.setChangeType(changeType);
        change.setPayStatus(payStatus);
        change.setChangeCount(newChangeCount);
        change.setStatus(1);
        change.setRemark(changeType == 1 ? "平价改签" : (changeType == 2 ? "待补差价" : "待退差价"));
        changeMapper.insertChange(change);
        return changeMapper.selectChangeById(change.getId());
    }

    @Override
    public PageResult<ChangeVO> pageMyChanges(Integer pageNum, Integer pageSize) {
        return pageChanges(null, SecurityUtils.getUserId(), null, pageNum, pageSize);
    }

    @Override
    public PageResult<ChangeVO> pageAdminChanges(String keyword, Long userId, Integer payStatus,
                                                 Integer pageNum, Integer pageSize) {
        return pageChanges(keyword, userId, payStatus, pageNum, pageSize);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ChangeVO settleChange(Long id, Boolean approve) {
        if (Boolean.FALSE.equals(approve)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "改签已生效，不支持撤销；如需差额处理请确认结算");
        }
        ChangeVO change = changeMapper.selectChangeById(id);
        if (change == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "改签记录不存在");
        }
        if (!Integer.valueOf(0).equals(change.getPayStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "该改签差额已处理，请勿重复结算");
        }
        BigDecimal diff = change.getDiffAmount() == null ? BigDecimal.ZERO : change.getDiffAmount();
        BigDecimal payDelta = diff.compareTo(BigDecimal.ZERO) > 0 ? diff : BigDecimal.ZERO;
        BigDecimal refundDelta = diff.compareTo(BigDecimal.ZERO) < 0 ? diff.abs() : BigDecimal.ZERO;
        int targetPayStatus = payDelta.compareTo(BigDecimal.ZERO) > 0 ? 1 : 2;
        changeMapper.settleOrderAmount(orderIdByNo(change.getOrderNo()), payDelta, refundDelta);
        String remark = payDelta.compareTo(BigDecimal.ZERO) > 0
                ? "管理员确认补差价 ¥" + payDelta
                : "管理员确认退差价 ¥" + refundDelta;
        changeMapper.updateChangePayStatus(id, targetPayStatus, SecurityUtils.getUserId(), remark);
        return changeMapper.selectChangeById(id);
    }

    @Override
    public Map<String, Object> getStats() {
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("total", nvl(changeMapper.countChanges(null, null, null)));
        stats.put("pending", nvl(changeMapper.countChanges(null, null, 0)));
        stats.put("settled", nvl(changeMapper.countChanges(null, null, 1))
                + nvl(changeMapper.countChanges(null, null, 2)));
        return stats;
    }

    // ------------------------------------------------------------------ 私有方法

    private PageResult<ChangeVO> pageChanges(String keyword, Long userId, Integer payStatus,
                                             Integer pageNum, Integer pageSize) {
        int page = Math.max(1, pageNum == null ? 1 : pageNum);
        int size = Math.min(100, Math.max(1, pageSize == null ? 10 : pageSize));
        int offset = (page - 1) * size;
        String kw = keyword == null || keyword.isBlank() ? null : keyword.trim();
        List<ChangeVO> rows = changeMapper.pageChanges(kw, userId, payStatus, offset, size);
        long total = nvl(changeMapper.countChanges(kw, userId, payStatus));
        return PageResult.of(rows, total, page, size);
    }

    private Orders requireOrder(String orderNo, Long userId) {
        Orders order = ordersMapper.selectOne(Wrappers.<Orders>lambdaQuery()
                .eq(Orders::getOrderNo, orderNo)
                .eq(Orders::getDeleted, 0));
        if (order == null || !userId.equals(order.getUserId())) {
            throw new BusinessException(ResultCode.NOT_FOUND, "订单不存在");
        }
        if ((order.getOrderStatus() != 2 && order.getOrderStatus() != 5)
                || !Integer.valueOf(1).equals(order.getPayStatus())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "仅已支付且未退票的订单可申请改签");
        }
        return order;
    }

    private List<OrderItem> loadOrderItems(Long orderId) {
        return orderItemMapper.selectList(Wrappers.<OrderItem>lambdaQuery()
                .eq(OrderItem::getOrderId, orderId)
                .eq(OrderItem::getStatus, 1)
                .eq(OrderItem::getDeleted, 0)
                .orderByAsc(OrderItem::getId));
    }

    private Long orderIdByNo(String orderNo) {
        Orders order = ordersMapper.selectOne(Wrappers.<Orders>lambdaQuery()
                .eq(Orders::getOrderNo, orderNo).eq(Orders::getDeleted, 0));
        if (order == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "关联订单不存在");
        }
        return order.getId();
    }

    private String joinIds(List<Long> ids) {
        return ids == null ? "" : ids.stream().map(String::valueOf).reduce((a, b) -> a + "," + b).orElse("");
    }

    private int nvlInt(Integer v) {
        return v == null ? 0 : v;
    }

    private long nvl(Long v) {
        return v == null ? 0 : v;
    }
}
