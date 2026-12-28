package com.movie.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.movie.common.PageResult;
import com.movie.dto.RefundApplyDTO;
import com.movie.entity.OrderItem;
import com.movie.entity.Orders;
import com.movie.entity.PaymentRecord;
import com.movie.entity.RefundRecord;
import com.movie.entity.Schedule;
import com.movie.entity.Ticket;
import com.movie.enums.OrderStatusEnum;
import com.movie.enums.ResultCode;
import com.movie.exception.BusinessException;
import com.movie.mapper.OrderItemMapper;
import com.movie.mapper.OrdersMapper;
import com.movie.mapper.PaymentRecordMapper;
import com.movie.mapper.RefundRecordMapper;
import com.movie.mapper.ScheduleMapper;
import com.movie.mapper.ScheduleSeatMapper;
import com.movie.mapper.TicketMapper;
import com.movie.query.PageQuery;
import com.movie.service.RefundService;
import com.movie.service.SysMessageService;
import com.movie.service.SystemConfigService;
import com.movie.utils.BusinessNoGenerator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 退票服务实现：按 sys_config 规则校验退票时间，审核通过后同步更新订单/座位/电子票/退款记录
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RefundServiceImpl implements RefundService {

    private final RefundRecordMapper refundRecordMapper;
    private final OrdersMapper ordersMapper;
    private final OrderItemMapper orderItemMapper;
    private final ScheduleMapper scheduleMapper;
    private final ScheduleSeatMapper scheduleSeatMapper;
    private final TicketMapper ticketMapper;
    private final PaymentRecordMapper paymentRecordMapper;
    private final SystemConfigService systemConfigService;
    private final SysMessageService sysMessageService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RefundRecord applyRefund(Long userId, RefundApplyDTO dto) {
        Orders order = ordersMapper.selectOne(Wrappers.<Orders>lambdaQuery()
                .eq(Orders::getOrderNo, dto.getOrderNo())
                .last("LIMIT 1"));
        if (order == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "订单不存在");
        }
        if (!userId.equals(order.getUserId())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权操作他人订单");
        }
        if (!Integer.valueOf(OrderStatusEnum.PAID.getCode()).equals(order.getOrderStatus())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "仅已支付且未退票的订单可申请退票");
        }

        // 退票时间规则：距开场不少于 before.start.minutes，且不得在 banned.within.minutes 内
        Schedule schedule = scheduleMapper.selectById(order.getScheduleId());
        if (schedule == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "场次不存在");
        }
        int beforeStart = systemConfigService.getInt("refund.before.start.minutes", 30);
        int bannedWithin = systemConfigService.getInt("refund.banned.within.minutes", 10);
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime deadline = schedule.getStartTime().minusMinutes(beforeStart);
        LocalDateTime hardFloor = schedule.getStartTime().minusMinutes(bannedWithin);
        if (now.isAfter(deadline) || !now.isBefore(hardFloor)) {
            log.warn("退票时间不允许: orderNo={}, startTime={}, now={}",
                    order.getOrderNo(), schedule.getStartTime(), now);
            throw new BusinessException(ResultCode.REFUND_NOT_ALLOWED,
                    "距开场不足 " + beforeStart + " 分钟，或已进入开场前 " + bannedWithin + " 分钟禁退区，无法退票");
        }

        Long pendingOrDone = refundRecordMapper.selectCount(Wrappers.<RefundRecord>lambdaQuery()
                .eq(RefundRecord::getOrderNo, order.getOrderNo())
                .in(RefundRecord::getRefundStatus, List.of(0, 1)));
        if (pendingOrDone != null && pendingOrDone > 0) {
            throw new BusinessException(ResultCode.CONFLICT, "该订单已存在待审核或已完成的退票申请");
        }

        BigDecimal refundAmount = order.getPayAmount().subtract(order.getRefundAmount());
        RefundRecord record = new RefundRecord();
        record.setRefundNo(BusinessNoGenerator.generate("RF"));
        record.setOrderNo(order.getOrderNo());
        record.setUserId(userId);
        record.setAmount(refundAmount);
        record.setRefundReason(dto.getReason());
        record.setRefundStatus(0);
        refundRecordMapper.insert(record);

        sysMessageService.send(userId, "退票申请已提交",
                "订单 " + order.getOrderNo() + " 的退票申请已提交，等待管理员审核。",
                3, order.getOrderNo());
        return record;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RefundRecord auditRefund(Long refundId, Boolean approve, Long adminUserId) {
        RefundRecord refund = refundRecordMapper.selectById(refundId);
        if (refund == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "退票申请不存在");
        }
        if (!Integer.valueOf(0).equals(refund.getRefundStatus())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "该退票申请已审核，请勿重复操作");
        }

        LocalDateTime now = LocalDateTime.now();
        RefundRecord update = new RefundRecord();
        update.setId(refundId);
        update.setAuditUserId(adminUserId);
        update.setAuditTime(now);

        if (!approve) {
            update.setRefundStatus(2);
            refundRecordMapper.updateById(update);
            sysMessageService.send(refund.getUserId(), "退票申请未通过",
                    "订单 " + refund.getOrderNo() + " 的退票申请未通过审核。",
                    3, refund.getOrderNo());
            return refundRecordMapper.selectById(refundId);
        }

        Orders order = ordersMapper.selectOne(Wrappers.<Orders>lambdaQuery()
                .eq(Orders::getOrderNo, refund.getOrderNo())
                .last("LIMIT 1"));
        if (order == null || !Integer.valueOf(OrderStatusEnum.PAID.getCode()).equals(order.getOrderStatus())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "订单状态已变更，无法完成退票审核");
        }

        update.setRefundStatus(1);
        refundRecordMapper.updateById(update);

        Orders orderUpdate = new Orders();
        orderUpdate.setId(order.getId());
        orderUpdate.setOrderStatus(OrderStatusEnum.REFUNDED.getCode());
        orderUpdate.setPayStatus(2);
        orderUpdate.setRefundAmount(refund.getAmount());
        orderUpdate.setRefundTime(now);
        ordersMapper.updateById(orderUpdate);

        OrderItem itemUpdate = new OrderItem();
        itemUpdate.setStatus(3);
        orderItemMapper.update(itemUpdate, Wrappers.<OrderItem>lambdaQuery()
                .eq(OrderItem::getOrderId, order.getId()));

        scheduleSeatMapper.markRefundedByOrder(order.getId());

        Ticket ticketUpdate = new Ticket();
        ticketUpdate.setTicketStatus(3);
        ticketMapper.update(ticketUpdate, Wrappers.<Ticket>lambdaQuery()
                .eq(Ticket::getOrderId, order.getId()));

        PaymentRecord paymentUpdate = new PaymentRecord();
        paymentUpdate.setPayStatus(3);
        paymentRecordMapper.update(paymentUpdate, Wrappers.<PaymentRecord>lambdaQuery()
                .eq(PaymentRecord::getOrderNo, order.getOrderNo())
                .eq(PaymentRecord::getPayStatus, 1));

        sysMessageService.send(refund.getUserId(), "退票完成通知",
                "订单 " + order.getOrderNo() + " 退票成功，退款 ¥" + refund.getAmount() + " 已原路退回。",
                3, order.getOrderNo());
        log.info("退票审核通过并完成退款: orderNo={}, refundNo={}, amount={}",
                order.getOrderNo(), refund.getRefundNo(), refund.getAmount());
        return refundRecordMapper.selectById(refundId);
    }

    @Override
    public PageResult<RefundRecord> pageMyRefunds(Long userId, PageQuery query) {
        IPage<RefundRecord> page = refundRecordMapper.selectPage(
                new Page<>(query.getPageNum(), query.getPageSize()),
                Wrappers.<RefundRecord>lambdaQuery()
                        .eq(RefundRecord::getUserId, userId)
                        .orderByDesc(RefundRecord::getCreateTime));
        return PageResult.of(page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Override
    public PageResult<RefundRecord> pageAllRefunds(PageQuery query, Integer refundStatus) {
        IPage<RefundRecord> page = refundRecordMapper.selectPage(
                new Page<>(query.getPageNum(), query.getPageSize()),
                Wrappers.<RefundRecord>lambdaQuery()
                        .eq(refundStatus != null, RefundRecord::getRefundStatus, refundStatus)
                        .orderByDesc(RefundRecord::getCreateTime));
        return PageResult.of(page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize());
    }
}
