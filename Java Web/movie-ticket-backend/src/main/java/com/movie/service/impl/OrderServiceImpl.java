package com.movie.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.movie.common.PageResult;
import com.movie.dto.CreateOrderDTO;
import com.movie.entity.Cinema;
import com.movie.entity.Coupon;
import com.movie.entity.Hall;
import com.movie.entity.Movie;
import com.movie.entity.OrderItem;
import com.movie.entity.Orders;
import com.movie.entity.PaymentRecord;
import com.movie.entity.Schedule;
import com.movie.entity.ScheduleSeat;
import com.movie.entity.Ticket;
import com.movie.enums.OrderStatusEnum;
import com.movie.enums.ResultCode;
import com.movie.enums.SeatStatusEnum;
import com.movie.exception.BusinessException;
import com.movie.mapper.CinemaMapper;
import com.movie.mapper.CouponMapper;
import com.movie.mapper.HallMapper;
import com.movie.mapper.MovieMapper;
import com.movie.mapper.OrderItemMapper;
import com.movie.mapper.OrdersMapper;
import com.movie.mapper.PaymentRecordMapper;
import com.movie.mapper.ScheduleMapper;
import com.movie.mapper.ScheduleSeatMapper;
import com.movie.mapper.TicketMapper;
import com.movie.query.PageQuery;
import com.movie.service.CouponService;
import com.movie.service.OrderService;
import com.movie.service.ShowtimeService;
import com.movie.service.SysMessageService;
import com.movie.service.SystemConfigService;
import com.movie.utils.BusinessNoGenerator;
import com.movie.vo.OrderVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 订单服务实现：创建订单、锁定座位、生成订单明细在同一事务中完成
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderServiceImpl implements OrderService {

    private final OrdersMapper ordersMapper;
    private final OrderItemMapper orderItemMapper;
    private final ScheduleSeatMapper scheduleSeatMapper;
    private final ScheduleMapper scheduleMapper;
    private final MovieMapper movieMapper;
    private final CinemaMapper cinemaMapper;
    private final HallMapper hallMapper;
    private final TicketMapper ticketMapper;
    private final PaymentRecordMapper paymentRecordMapper;
    private final ShowtimeService showtimeService;
    private final SystemConfigService systemConfigService;
    private final SysMessageService sysMessageService;
    private final CouponService couponService;
    private final CouponMapper couponMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OrderVO createOrder(Long userId, CreateOrderDTO dto) {
        Long scheduleId = dto.getScheduleId();
        Schedule schedule = showtimeService.getSellableSchedule(scheduleId);
        showtimeService.releaseExpiredLocks(scheduleId);

        List<Long> seatIds = new LinkedHashSet<>(dto.getSeatIds()).stream().toList();
        int maxTickets = systemConfigService.getInt("order.max.tickets", 6);
        if (seatIds.isEmpty() || seatIds.size() > maxTickets) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "购票数量须为 1-" + maxTickets + " 张");
        }
        Long duplicated = orderItemMapper.countDuplicateSeats(userId, scheduleId, seatIds);
        if (duplicated != null && duplicated > 0) {
            throw new BusinessException(ResultCode.CONFLICT, "同一用户、同一场次不能重复提交相同座位");
        }

        Map<Long, ScheduleSeat> seatMap = scheduleSeatMapper.selectList(
                        Wrappers.<ScheduleSeat>lambdaQuery()
                                .eq(ScheduleSeat::getScheduleId, scheduleId)
                                .in(ScheduleSeat::getSeatId, seatIds))
                .stream().collect(Collectors.toMap(ScheduleSeat::getSeatId, Function.identity()));
        if (seatMap.size() != seatIds.size()) {
            throw new BusinessException(ResultCode.NOT_FOUND, "部分座位不属于当前场次");
        }

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime expireTime = now.plusMinutes(systemConfigService.getInt("order.expire.minutes", 10));
        BigDecimal totalAmount = schedule.getPrice().multiply(BigDecimal.valueOf(seatIds.size()));
        String orderNo = BusinessNoGenerator.generate("MT");

        // 可选优惠券：同一事务内校验 + CAS 核销，失败抛异常回滚整单；不传 userCouponId 时金额口径与原先完全一致
        BigDecimal discountAmount = BigDecimal.ZERO;
        BigDecimal payAmount = totalAmount;
        Long couponId = null;
        if (dto.getUserCouponId() != null) {
            CouponService.AppliedCoupon applied = couponService.applyForOrder(
                    userId, dto.getUserCouponId(), schedule, seatIds.size(), totalAmount, orderNo, now);
            discountAmount = applied.discountAmount();
            payAmount = applied.payAmount();
            couponId = applied.couponId();
        }

        // 1. 创建订单主表（先取订单 ID 供座位占用使用）
        Orders order = new Orders();
        order.setOrderNo(orderNo);
        order.setUserId(userId);
        order.setScheduleId(scheduleId);
        order.setTotalAmount(totalAmount);
        order.setOriginalAmount(totalAmount);
        order.setCouponId(couponId);
        order.setUserCouponId(dto.getUserCouponId());
        order.setDiscountAmount(discountAmount);
        order.setPayAmount(payAmount);
        order.setRefundAmount(BigDecimal.ZERO);
        order.setOrderStatus(OrderStatusEnum.PENDING_PAY.getCode());
        order.setPayStatus(0);
        order.setExpireTime(expireTime);
        order.setRemark(dto.getRemark());
        ordersMapper.insert(order);

        // 2. 乐观锁 CAS 锁定座位（与订单、明细同事务）
        for (Long seatId : seatIds) {
            ScheduleSeat row = seatMap.get(seatId);
            int fromStatus = row.getStatus();
            if (fromStatus == SeatStatusEnum.AVAILABLE.getCode()
                    || fromStatus == SeatStatusEnum.REFUNDED.getCode()) {
                // 可选 / 已退票座位 -> 锁定
            } else if (fromStatus == SeatStatusEnum.LOCKED.getCode()
                    && userId.equals(row.getLockUserId())
                    && row.getLockExpireTime() != null
                    && row.getLockExpireTime().isAfter(now)) {
                // 用户已通过临时锁座接口预锁，续期至订单支付截止时间
            } else {
                throw new BusinessException(ResultCode.SEAT_NOT_AVAILABLE,
                        "座位 " + row.getSeatCode() + " 已被占用，请重新选座");
            }
            int affected = scheduleSeatMapper.casUpdate(
                    scheduleId, seatId, fromStatus, SeatStatusEnum.LOCKED.getCode(),
                    userId, expireTime, order.getId(), row.getVersion());
            if (affected != 1) {
                throw new BusinessException(ResultCode.SEAT_NOT_AVAILABLE,
                        "座位 " + row.getSeatCode() + " 并发冲突，请重新选座");
            }
        }

        // 3. 生成订单明细
        for (Long seatId : seatIds) {
            OrderItem item = new OrderItem();
            item.setOrderId(order.getId());
            item.setScheduleId(scheduleId);
            item.setSeatId(seatId);
            item.setSeatCode(seatMap.get(seatId).getSeatCode());
            item.setTicketPrice(schedule.getPrice());
            item.setStatus(1);
            orderItemMapper.insert(item);
        }

        sysMessageService.send(userId, "订单创建成功",
                "订单 " + order.getOrderNo() + " 已创建，请在 " + expireTime + " 前完成支付，超时座位将自动释放。",
                1, order.getOrderNo());
        return buildOrderVO(order);
    }

    @Override
    public PageResult<OrderVO> pageMyOrders(Long userId, PageQuery query, Integer orderStatus) {
        IPage<Orders> page = ordersMapper.selectPage(
                new Page<>(query.getPageNum(), query.getPageSize()),
                Wrappers.<Orders>lambdaQuery()
                        .eq(Orders::getUserId, userId)
                        .eq(orderStatus != null, Orders::getOrderStatus, orderStatus)
                        .orderByDesc(Orders::getCreateTime));
        return toPageResult(page);
    }

    @Override
    public PageResult<OrderVO> pageAllOrders(PageQuery query, Integer orderStatus) {
        IPage<Orders> page = ordersMapper.selectPage(
                new Page<>(query.getPageNum(), query.getPageSize()),
                Wrappers.<Orders>lambdaQuery()
                        .eq(orderStatus != null, Orders::getOrderStatus, orderStatus)
                        .orderByDesc(Orders::getCreateTime));
        return toPageResult(page);
    }

    @Override
    public OrderVO getOrderDetail(Long userId, String orderNo, boolean admin) {
        Orders order = requireOrder(orderNo);
        if (!admin && !userId.equals(order.getUserId())) {
            throw new BusinessException(ResultCode.FORBIDDEN);
        }
        return buildOrderVO(order);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancelOrderByUser(Long userId, String orderNo) {
        Orders order = requireOrder(orderNo);
        if (!userId.equals(order.getUserId())) {
            throw new BusinessException(ResultCode.FORBIDDEN);
        }
        if (!Integer.valueOf(OrderStatusEnum.PENDING_PAY.getCode()).equals(order.getOrderStatus())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "当前订单状态不允许取消");
        }
        cancelOrderInternal(order);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int cancelExpiredOrders() {
        List<Orders> expired = ordersMapper.selectList(Wrappers.<Orders>lambdaQuery()
                .eq(Orders::getOrderStatus, OrderStatusEnum.PENDING_PAY.getCode())
                .lt(Orders::getExpireTime, LocalDateTime.now()));
        for (Orders order : expired) {
            try {
                cancelOrderInternal(order);
            } catch (Exception e) {
                log.error("取消超时订单失败: orderNo={}", order.getOrderNo(), e);
            }
        }
        return expired.size();
    }

    private void cancelOrderInternal(Orders order) {
        LocalDateTime now = LocalDateTime.now();
        Orders update = new Orders();
        update.setId(order.getId());
        update.setOrderStatus(OrderStatusEnum.CANCELLED.getCode());
        update.setCancelTime(now);
        ordersMapper.updateById(update);

        OrderItem itemUpdate = new OrderItem();
        itemUpdate.setStatus(2);
        orderItemMapper.update(itemUpdate, Wrappers.<OrderItem>lambdaQuery()
                .eq(OrderItem::getOrderId, order.getId())
                .eq(OrderItem::getStatus, 1));

        // 订单关联锁座释放为可选状态
        scheduleSeatMapper.releaseOrderLocks(order.getId());

        // 取消 / 超时退回已核销的优惠券（未用券时受影响行数为 0）
        couponService.releaseByOrderNo(order.getOrderNo());

        sysMessageService.send(order.getUserId(), "订单自动取消",
                "订单 " + order.getOrderNo() + " 因超时未支付已取消，锁定座位已释放。",
                1, order.getOrderNo());
        log.info("订单已取消并释放座位: orderNo={}", order.getOrderNo());
    }

    private PageResult<OrderVO> toPageResult(IPage<Orders> page) {
        List<OrderVO> records = page.getRecords().stream().map(this::buildOrderVO).toList();
        return PageResult.of(records, page.getTotal(), page.getCurrent(), page.getSize());
    }

    private Orders requireOrder(String orderNo) {
        Orders order = ordersMapper.selectOne(Wrappers.<Orders>lambdaQuery()
                .eq(Orders::getOrderNo, orderNo)
                .last("LIMIT 1"));
        if (order == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "订单不存在");
        }
        return order;
    }

    private OrderVO buildOrderVO(Orders order) {
        OrderVO vo = new OrderVO();
        vo.setId(order.getId());
        vo.setOrderNo(order.getOrderNo());
        vo.setUserId(order.getUserId());
        vo.setScheduleId(order.getScheduleId());
        vo.setTotalAmount(order.getTotalAmount());
        vo.setOriginalAmount(order.getOriginalAmount() == null ? order.getTotalAmount() : order.getOriginalAmount());
        vo.setPayAmount(order.getPayAmount());
        vo.setRefundAmount(order.getRefundAmount());
        vo.setDiscountAmount(order.getDiscountAmount() == null ? BigDecimal.ZERO : order.getDiscountAmount());
        vo.setCouponId(order.getCouponId());
        vo.setUserCouponId(order.getUserCouponId());
        if (order.getCouponId() != null) {
            Coupon coupon = couponMapper.selectById(order.getCouponId());
            vo.setCouponName(coupon == null ? "优惠券" : coupon.getName());
        }
        vo.setOrderStatus(order.getOrderStatus());
        vo.setPayStatus(order.getPayStatus());
        vo.setPayTime(order.getPayTime());
        vo.setCancelTime(order.getCancelTime());
        vo.setExpireTime(order.getExpireTime());
        vo.setRefundTime(order.getRefundTime());
        vo.setRemark(order.getRemark());
        vo.setCreateTime(order.getCreateTime());

        Schedule schedule = scheduleMapper.selectById(order.getScheduleId());
        if (schedule != null) {
            vo.setMovieId(schedule.getMovieId());
            vo.setStartTime(schedule.getStartTime());
            vo.setEndTime(schedule.getEndTime());
            Movie movie = movieMapper.selectById(schedule.getMovieId());
            Cinema cinema = cinemaMapper.selectById(schedule.getCinemaId());
            Hall hall = hallMapper.selectById(schedule.getHallId());
            vo.setMovieName(movie == null ? null : movie.getName());
            vo.setPosterUrl(movie == null ? null : movie.getPosterUrl());
            vo.setCinemaName(cinema == null ? null : cinema.getName());
            vo.setHallName(hall == null ? null : hall.getName());
        }
        vo.setItems(orderItemMapper.selectList(Wrappers.<OrderItem>lambdaQuery()
                .eq(OrderItem::getOrderId, order.getId())
                .orderByAsc(OrderItem::getSeatCode)));
        vo.setTickets(ticketMapper.selectList(Wrappers.<Ticket>lambdaQuery()
                .eq(Ticket::getOrderId, order.getId())
                .orderByAsc(Ticket::getSeatCode)));
        vo.setPayment(paymentRecordMapper.selectOne(Wrappers.<PaymentRecord>lambdaQuery()
                .eq(PaymentRecord::getOrderNo, order.getOrderNo())
                .orderByDesc(PaymentRecord::getId)
                .last("LIMIT 1")));
        return vo;
    }
}
