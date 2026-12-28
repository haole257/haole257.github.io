package com.movie.controller;

import com.movie.common.PageResult;
import com.movie.common.Result;
import com.movie.dto.RefundApplyDTO;
import com.movie.dto.RefundAuditDTO;
import com.movie.entity.RefundRecord;
import com.movie.query.PageQuery;
import com.movie.service.RefundService;
import com.movie.utils.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 退票申请与管理员审核接口
 */
@Tag(name = "退票管理")
@RestController
@RequestMapping
@RequiredArgsConstructor
public class RefundController {

    private final RefundService refundService;

    @Operation(summary = "用户申请退票")
    @PostMapping("/api/refunds/apply")
    public Result<RefundRecord> applyRefund(@Valid @RequestBody RefundApplyDTO dto) {
        return Result.success(refundService.applyRefund(SecurityUtils.getUserId(), dto));
    }

    @Operation(summary = "分页查询我的退票记录")
    @GetMapping("/api/refunds")
    public Result<PageResult<RefundRecord>> pageMyRefunds(@Valid PageQuery query) {
        return Result.success(refundService.pageMyRefunds(SecurityUtils.getUserId(), query));
    }

    @Operation(summary = "管理员分页查询退票申请")
    @GetMapping("/api/admin/refunds")
    public Result<PageResult<RefundRecord>> pageAllRefunds(@Valid PageQuery query,
                                                           @RequestParam(required = false) Integer refundStatus) {
        SecurityUtils.requireAdmin();
        return Result.success(refundService.pageAllRefunds(query, refundStatus));
    }

    @Operation(summary = "管理员审核退票申请")
    @PutMapping("/api/admin/refunds/{id}/audit")
    public Result<RefundRecord> auditRefund(@PathVariable Long id, @Valid @RequestBody RefundAuditDTO dto) {
        SecurityUtils.requireAdmin();
        return Result.success(refundService.auditRefund(id, dto.getApprove(), SecurityUtils.getUserId()));
    }
}
