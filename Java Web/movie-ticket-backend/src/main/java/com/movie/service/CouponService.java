package com.movie.service;

import com.movie.common.PageResult;
import com.movie.dto.CouponSaveDTO;
import com.movie.entity.Schedule;
import com.movie.query.PageQuery;
import com.movie.vo.AvailableCouponsVO;
import com.movie.vo.CouponStatsVO;
import com.movie.vo.CouponVO;
import com.movie.vo.UserCouponVO;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 优惠券服务：领券中心、券包、下单可用券、下单核销与退回、管理端维护
 */
public interface CouponService {

    /** 领券中心分页（仅发放中且在领取窗口内的券） */
    PageResult<CouponVO> pageCouponCenter(Long userId, PageQuery query);

    /** 领取优惠券（条件更新防并发超发） */
    UserCouponVO claim(Long userId, Long couponId);

    /** 我的券包，status 为空查全部（查询前先做懒过期） */
    List<UserCouponVO> listMyCoupons(Long userId, Integer status);

    /** 下单可用券试算：按场次单价 × 座位数计算原价，逐券判定可用性 */
    AvailableCouponsVO listAvailable(Long userId, Long scheduleId, Integer seatCount);

    /**
     * 下单事务内核销优惠券：校验 + CAS 核销，userCouponId 为空返回 null
     */
    AppliedCoupon applyForOrder(Long userId, Long userCouponId, Schedule schedule, int seatCount,
                                BigDecimal originalAmount, String orderNo, LocalDateTime now);

    /** 订单取消 / 超时退回优惠券 */
    int releaseByOrderNo(String orderNo);

    // ---------------- 管理端 ----------------

    PageResult<CouponVO> pageAdminCoupons(PageQuery query, Integer couponType, Integer status, String keyword);

    CouponVO createCoupon(CouponSaveDTO dto);

    CouponVO updateCoupon(Long id, CouponSaveDTO dto);

    void updateStatus(Long id, Integer status);

    void deleteCoupon(Long id);

    CouponStatsVO getStats(Long id);

    /**
     * 下单核销结果
     *
     * @param couponId       券定义 ID
     * @param userCouponId   用户券 ID
     * @param discountAmount 优惠金额
     * @param payAmount      优惠后应付金额
     */
    record AppliedCoupon(Long couponId, Long userCouponId, BigDecimal discountAmount, BigDecimal payAmount) {
    }
}
