package com.movie.controller;

import com.movie.common.PageResult;
import com.movie.common.Result;
import com.movie.dto.CouponSaveDTO;
import com.movie.dto.CouponStatusDTO;
import com.movie.query.PageQuery;
import com.movie.service.CouponService;
import com.movie.utils.SecurityUtils;
import com.movie.vo.CouponStatsVO;
import com.movie.vo.CouponVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理员优惠券管理接口（/api/admin/** 由 JwtInterceptor 强制校验 ADMIN 角色）
 */
@Tag(name = "管理员-优惠券管理")
@RestController
@RequestMapping("/api/admin/coupons")
@RequiredArgsConstructor
public class AdminCouponController {

    private final CouponService couponService;

    @Operation(summary = "分页查询优惠券（类型/状态/名称筛选）")
    @GetMapping
    public Result<PageResult<CouponVO>> pageCoupons(@Valid PageQuery query,
                                                    @RequestParam(required = false) Integer couponType,
                                                    @RequestParam(required = false) Integer status,
                                                    @RequestParam(required = false) String keyword) {
        SecurityUtils.requireAdmin();
        return Result.success(couponService.pageAdminCoupons(query, couponType, status, keyword));
    }

    @Operation(summary = "新建优惠券")
    @PostMapping
    public Result<CouponVO> createCoupon(@Valid @RequestBody CouponSaveDTO dto) {
        SecurityUtils.requireAdmin();
        return Result.success(couponService.createCoupon(dto));
    }

    @Operation(summary = "编辑优惠券（已产生领取记录时仅可改非核心字段）")
    @PutMapping("/{id}")
    public Result<CouponVO> updateCoupon(@PathVariable Long id, @Valid @RequestBody CouponSaveDTO dto) {
        SecurityUtils.requireAdmin();
        return Result.success(couponService.updateCoupon(id, dto));
    }

    @Operation(summary = "变更优惠券状态：1-发放中，2-已停发，3-已结束")
    @PostMapping("/{id}/status")
    public Result<Object> updateStatus(@PathVariable Long id, @Valid @RequestBody CouponStatusDTO dto) {
        SecurityUtils.requireAdmin();
        couponService.updateStatus(id, dto.getStatus());
        return Result.success();
    }

    @Operation(summary = "删除优惠券（仅未产生领取记录的券可删除）")
    @DeleteMapping("/{id}")
    public Result<Object> deleteCoupon(@PathVariable Long id) {
        SecurityUtils.requireAdmin();
        couponService.deleteCoupon(id);
        return Result.success();
    }

    @Operation(summary = "优惠券领取 / 使用统计")
    @GetMapping("/{id}/stats")
    public Result<CouponStatsVO> getStats(@PathVariable Long id) {
        SecurityUtils.requireAdmin();
        return Result.success(couponService.getStats(id));
    }
}
