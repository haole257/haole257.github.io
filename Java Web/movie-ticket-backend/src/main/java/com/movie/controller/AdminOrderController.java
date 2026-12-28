package com.movie.controller;

import com.movie.common.PageResult;
import com.movie.common.Result;
import com.movie.query.PageQuery;
import com.movie.service.OrderService;
import com.movie.utils.SecurityUtils;
import com.movie.vo.OrderVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理员订单查询接口
 */
@Tag(name = "管理员-订单管理")
@RestController
@RequestMapping("/api/admin/orders")
@RequiredArgsConstructor
public class AdminOrderController {

    private final OrderService orderService;

    @Operation(summary = "分页查询全部订单")
    @GetMapping
    public Result<PageResult<OrderVO>> pageOrders(@Valid PageQuery query,
                                                  @RequestParam(required = false) Integer orderStatus) {
        SecurityUtils.requireAdmin();
        return Result.success(orderService.pageAllOrders(query, orderStatus));
    }
}
