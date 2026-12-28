package com.movie.controller;

import com.movie.common.PageResult;
import com.movie.common.Result;
import com.movie.dto.CreateOrderDTO;
import com.movie.query.PageQuery;
import com.movie.service.OrderService;
import com.movie.utils.SecurityUtils;
import com.movie.vo.OrderVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 用户订单接口（仅访问当前登录用户自己的订单）
 */
@Tag(name = "订单管理")
@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    @Operation(summary = "创建订单（同事务锁座 + 生成订单明细）")
    @PostMapping
    public Result<OrderVO> createOrder(@Valid @RequestBody CreateOrderDTO dto) {
        return Result.success(orderService.createOrder(SecurityUtils.getUserId(), dto));
    }

    @Operation(summary = "分页查询我的订单")
    @GetMapping
    public Result<PageResult<OrderVO>> pageMyOrders(@Valid PageQuery query,
                                                    @RequestParam(required = false) Integer orderStatus) {
        return Result.success(orderService.pageMyOrders(SecurityUtils.getUserId(), query, orderStatus));
    }

    @Operation(summary = "查询订单详情（含明细、支付记录、电子票）")
    @GetMapping("/{orderNo}")
    public Result<OrderVO> getOrderDetail(@PathVariable String orderNo) {
        return Result.success(orderService.getOrderDetail(SecurityUtils.getUserId(), orderNo, false));
    }

    @Operation(summary = "取消待支付订单并释放座位")
    @PostMapping("/{orderNo}/cancel")
    public Result<Object> cancelOrder(@PathVariable String orderNo) {
        orderService.cancelOrderByUser(SecurityUtils.getUserId(), orderNo);
        return Result.success();
    }
}
