package com.movie.controller;

import com.movie.common.PageResult;
import com.movie.common.Result;
import com.movie.query.PageQuery;
import com.movie.service.CouponService;
import com.movie.utils.SecurityUtils;
import com.movie.vo.AvailableCouponsVO;
import com.movie.vo.CouponVO;
import com.movie.vo.UserCouponVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 用户端优惠券接口：领券中心、领券、我的券包、下单可用券
 */
@Tag(name = "优惠券")
@RestController
@RequestMapping("/api/coupons")
@RequiredArgsConstructor
public class CouponController {

    private final CouponService couponService;

    @Operation(summary = "领券中心分页（仅发放中且在领取窗口内的券）")
    @GetMapping
    public Result<PageResult<CouponVO>> pageCouponCenter(@Valid PageQuery query) {
        return Result.success(couponService.pageCouponCenter(SecurityUtils.getUserId(), query));
    }

    @Operation(summary = "领取优惠券")
    @PostMapping("/{id}/claim")
    public Result<UserCouponVO> claim(@PathVariable Long id) {
        return Result.success("领取成功", couponService.claim(SecurityUtils.getUserId(), id));
    }

    @Operation(summary = "我的券包（status 可选：0-未使用，1-已使用，2-已过期）")
    @GetMapping("/my")
    public Result<List<UserCouponVO>> listMyCoupons(@RequestParam(required = false) Integer status) {
        return Result.success(couponService.listMyCoupons(SecurityUtils.getUserId(), status));
    }

    @Operation(summary = "下单可用券试算（按场次单价 × 座位数计算原价）")
    @GetMapping("/available")
    public Result<AvailableCouponsVO> listAvailable(@RequestParam Long scheduleId,
                                                    @RequestParam(defaultValue = "1") Integer seatCount) {
        return Result.success(couponService.listAvailable(SecurityUtils.getUserId(), scheduleId, seatCount));
    }
}
