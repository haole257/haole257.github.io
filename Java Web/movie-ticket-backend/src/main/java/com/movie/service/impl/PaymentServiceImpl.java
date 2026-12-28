package com.movie.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.movie.dto.MockPayDTO;
import com.movie.dto.PaymentCallbackDTO;
import com.movie.entity.OrderItem;
import com.movie.entity.Orders;
import com.movie.entity.PaymentRecord;
import com.movie.entity.Ticket;
import com.movie.enums.OrderStatusEnum;
import com.movie.enums.ResultCode;
import com.movie.exception.BusinessException;
import com.movie.mapper.OrderItemMapper;
import com.movie.mapper.OrdersMapper;
import com.movie.mapper.PaymentRecordMapper;
import com.movie.mapper.ScheduleSeatMapper;
import com.movie.mapper.TicketMapper;
import com.movie.service.OrderService;
import com.movie.service.PaymentService;
import com.movie.service.SysMessageService;
import com.movie.utils.BusinessNoGenerator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 模拟支付服务实现：严格校验订单号、金额、支付状态与归属，保证幂等不重复出票
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentServiceImpl implements PaymentService {

    private final OrdersMapper ordersMapper;
    private final OrderItemMapper orderItemMapper;
    private final PaymentRecordMapper paymentRecordMapper;
    private final ScheduleSeatMapper scheduleSeatMapper;
    private final TicketMapper ticketMapper;
    private final OrderService orderService;
    private final SysMessageService sysMessageService;
    private final TransactionTemplate requiresNewTransactionTemplate;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PaymentRecord mockPay(Long userId, MockPayDTO dto) {
        Orders order = requireOwnedOrder(userId, dto.getOrderNo());
        PaymentRecord success = findSuccessPayment(order.getOrderNo());
        if (success != null) {
            log.info("重复支付请求，幂等返回已有支付记录: orderNo={}", order.getOrderNo());
            return success;
        }
        if (Boolean.TRUE.equals(dto.getSimulateFail())) {
            PaymentRecord failed = new PaymentRecord();
            failed.setPaymentNo(BusinessNoGenerator.generate("PAY"));
            failed.setOrderNo(order.getOrderNo());
            failed.setUserId(userId);
            failed.setAmount(order.getPayAmount());
            failed.setPayMethod("MOCK");
            failed.setPayStatus(2);
            failed.setPayTime(LocalDateTime.now());
            failed.setCallbackTime(LocalDateTime.now());
            // 失败记录独立事务提交，避免因抛出异常回滚
            requiresNewTransactionTemplate.execute(status -> {
                paymentRecordMapper.insert(failed);
                return failed;
            });
            log.warn("模拟支付失败: orderNo={}, amount={}", order.getOrderNo(), order.getPayAmount());
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "模拟支付失败，请重试");
        }

        PaymentCallbackDTO callback = new PaymentCallbackDTO();
        callback.setOrderNo(order.getOrderNo());
        callback.setAmount(order.getPayAmount());
        callback.setTransactionNo(BusinessNoGenerator.generate("MOCKTX"));
        callback.setPayStatus(1);
        return processPayment(userId, callback);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PaymentRecord handleCallback(Long userId, PaymentCallbackDTO dto) {
        return processPayment(userId, dto);
    }

    private PaymentRecord processPayment(Long userId, PaymentCallbackDTO dto) {
        log.info("收到支付回调: orderNo={}, amount={}, transactionNo={}, payStatus={}",
                dto.getOrderNo(), dto.getAmount(), dto.getTransactionNo(), dto.getPayStatus());

        Orders order = requireOwnedOrder(userId, dto.getOrderNo());

        // 回调金额校验
        if (dto.getAmount() == null || order.getPayAmount().compareTo(dto.getAmount()) != 0) {
            log.error("回调金额校验失败: orderNo={}, expect={}, actual={}",
                    order.getOrderNo(), order.getPayAmount(), dto.getAmount());
            throw new BusinessException(ResultCode.BAD_REQUEST, "回调金额与订单实付金额不一致");
        }
        // 回调状态校验
        if (!Integer.valueOf(1).equals(dto.getPayStatus())) {
            log.warn("异常/失败支付回调: orderNo={}, payStatus={}", order.getOrderNo(), dto.getPayStatus());
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "支付回调状态异常，支付未完成");
        }
        // 幂等校验：已存在成功支付记录时直接返回，不重复出票
        PaymentRecord success = findSuccessPayment(order.getOrderNo());
        if (success != null
                || Integer.valueOf(OrderStatusEnum.PAID.getCode()).equals(order.getOrderStatus())
                || Integer.valueOf(OrderStatusEnum.FINISHED.getCode()).equals(order.getOrderStatus())) {
            log.info("重复回调，直接幂等返回: orderNo={}", order.getOrderNo());
            return success != null ? success : buildPaymentRecord(order, dto, 1);
        }
        // 订单超时校验（取消操作需独立事务提交，避免随本次支付失败一起回滚）
        if (order.getExpireTime() != null && order.getExpireTime().isBefore(LocalDateTime.now())) {
            log.warn("支付超时，订单自动取消: orderNo={}", order.getOrderNo());
            requiresNewTransactionTemplate.executeWithoutResult(
                    status -> orderService.cancelOrderByUser(userId, order.getOrderNo()));
            throw new BusinessException(ResultCode.ORDER_EXPIRED);
        }
        if (!Integer.valueOf(OrderStatusEnum.PENDING_PAY.getCode()).equals(order.getOrderStatus())) {
            log.warn("订单状态不允许支付: orderNo={}, status={}", order.getOrderNo(), order.getOrderStatus());
            throw new BusinessException(ResultCode.PAYMENT_ALREADY_DONE);
        }

        LocalDateTime now = LocalDateTime.now();
        PaymentRecord payment = buildPaymentRecord(order, dto, 1);
        payment.setPayTime(now);
        payment.setCallbackTime(now);
        paymentRecordMapper.insert(payment);

        Orders orderUpdate = new Orders();
        orderUpdate.setId(order.getId());
        orderUpdate.setOrderStatus(OrderStatusEnum.PAID.getCode());
        orderUpdate.setPayStatus(1);
        orderUpdate.setPayTime(now);
        ordersMapper.updateById(orderUpdate);

        // 座位状态 1-已锁定 -> 2-已售出
        scheduleSeatMapper.markSoldByOrder(order.getId(), userId);

        // 生成电子票
        List<OrderItem> items = orderItemMapper.selectList(Wrappers.<OrderItem>lambdaQuery()
                .eq(OrderItem::getOrderId, order.getId())
                .orderByAsc(OrderItem::getSeatCode));
        for (OrderItem item : items) {
            String ticketNo = BusinessNoGenerator.generate("TK");
            Ticket ticket = new Ticket();
            ticket.setTicketNo(ticketNo);
            ticket.setOrderId(order.getId());
            ticket.setOrderItemId(item.getId());
            ticket.setUserId(userId);
            ticket.setScheduleId(item.getScheduleId());
            ticket.setSeatId(item.getSeatId());
            ticket.setSeatCode(item.getSeatCode());
            ticket.setQrCode("MOVIETICKET|" + ticketNo + "|" + item.getSeatCode());
            ticket.setTicketStatus(1);
            ticketMapper.insert(ticket);
        }

        sysMessageService.send(userId, "支付成功通知",
                "订单 " + order.getOrderNo() + " 支付成功，共 " + items.size() + " 张电子票已生成。",
                2, order.getOrderNo());
        log.info("支付成功并出票: orderNo={}, paymentNo={}, tickets={}",
                order.getOrderNo(), payment.getPaymentNo(), items.size());
        return payment;
    }

    private Orders requireOwnedOrder(Long userId, String orderNo) {
        Orders order = ordersMapper.selectOne(Wrappers.<Orders>lambdaQuery()
                .eq(Orders::getOrderNo, orderNo)
                .last("LIMIT 1"));
        if (order == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "订单不存在");
        }
        if (!userId.equals(order.getUserId())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权操作他人订单");
        }
        return order;
    }

    private PaymentRecord findSuccessPayment(String orderNo) {
        return paymentRecordMapper.selectOne(Wrappers.<PaymentRecord>lambdaQuery()
                .eq(PaymentRecord::getOrderNo, orderNo)
                .eq(PaymentRecord::getPayStatus, 1)
                .last("LIMIT 1"));
    }

    private PaymentRecord buildPaymentRecord(Orders order, PaymentCallbackDTO dto, int payStatus) {
        PaymentRecord payment = new PaymentRecord();
        payment.setPaymentNo(BusinessNoGenerator.generate("PAY"));
        payment.setOrderNo(order.getOrderNo());
        payment.setUserId(order.getUserId());
        payment.setAmount(dto.getAmount());
        payment.setPayMethod(dto.getPayMethod() == null || dto.getPayMethod().isBlank()
                ? "MOCK" : dto.getPayMethod());
        payment.setPayStatus(payStatus);
        payment.setTransactionNo(dto.getTransactionNo());
        return payment;
    }
}
