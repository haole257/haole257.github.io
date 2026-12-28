package com.movie.utils;

import com.movie.entity.Coupon;
import com.movie.entity.UserCoupon;
import com.movie.vo.CouponCheckResult;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Arrays;

/**
 * 优惠券试算纯函数（无状态、无 Spring 依赖，便于单元测试）
 * 前端「下单可用券」预览与后端下单事务内核销共用同一套判定口径
 */
public final class CouponCalculator {

    /** 最低支付金额：1 分钱，避免 0 元订单 */
    public static final BigDecimal MIN_PAY_AMOUNT = new BigDecimal("0.01");

    private static final BigDecimal TEN = new BigDecimal("10");

    private CouponCalculator() {
    }

    /**
     * 判断一张用户券能否用于当前订单并计算优惠金额
     *
     * @param coupon         券定义
     * @param userCoupon     用户券
     * @param originalAmount 订单原始金额（票价合计）
     * @param movieId        场次所属电影 ID
     * @param cinemaId       场次所属影院 ID
     * @param scheduleId     场次 ID
     * @param now            当前时间（便于测试注入）
     * @return 可用性、不可用原因、优惠金额、应付金额
     */
    public static CouponCheckResult check(Coupon coupon, UserCoupon userCoupon, BigDecimal originalAmount,
                                          Long movieId, Long cinemaId, Long scheduleId, LocalDateTime now) {
        if (coupon == null || userCoupon == null) {
            return CouponCheckResult.unavailable("优惠券不存在");
        }
        if (coupon.getDeleted() != null && coupon.getDeleted() == 1) {
            return CouponCheckResult.unavailable("优惠券已失效");
        }
        if (userCoupon.getStatus() == null || userCoupon.getStatus() != 0) {
            return CouponCheckResult.unavailable(userCouponStatusText(userCoupon.getStatus()));
        }
        Integer couponStatus = coupon.getStatus();
        if (couponStatus != null && couponStatus == 0) {
            return CouponCheckResult.unavailable("优惠券尚未发放");
        }
        if (couponStatus != null && couponStatus == 3) {
            return CouponCheckResult.unavailable("优惠券活动已结束");
        }

        LocalDateTime effectiveNow = now == null ? LocalDateTime.now() : now;
        if (userCoupon.getExpireTime() != null && !userCoupon.getExpireTime().isAfter(effectiveNow)) {
            return CouponCheckResult.unavailable("优惠券已过期");
        }
        if (coupon.getStartTime() != null && effectiveNow.isBefore(coupon.getStartTime())) {
            return CouponCheckResult.unavailable("优惠券尚未到可用时间");
        }
        if (coupon.getEndTime() != null && effectiveNow.isAfter(coupon.getEndTime())) {
            return CouponCheckResult.unavailable("优惠券已过有效期");
        }

        if (originalAmount == null || originalAmount.compareTo(MIN_PAY_AMOUNT) <= 0) {
            return CouponCheckResult.unavailable("订单金额过低，无法使用优惠券");
        }
        BigDecimal origin = originalAmount.setScale(2, RoundingMode.HALF_UP);

        BigDecimal minAmount = coupon.getMinAmount() == null ? BigDecimal.ZERO : coupon.getMinAmount();
        if (origin.compareTo(minAmount) < 0) {
            return CouponCheckResult.unavailable("订单满 " + plain(minAmount) + " 元可用");
        }
        if (!scopeMatched(coupon, movieId, cinemaId, scheduleId)) {
            return CouponCheckResult.unavailable(scopeText(coupon.getScopeType()));
        }

        Integer type = coupon.getCouponType();
        if (type == null || type < 1 || type > 4) {
            return CouponCheckResult.unavailable("优惠券类型异常");
        }

        BigDecimal discount;
        if (type == 2) {
            // 折扣券：8.50 表示 8.5 折，优惠金额 = 原价 × (10 - 折扣率) / 10，受最高优惠上限约束
            BigDecimal rate = coupon.getDiscountRate();
            if (rate == null || rate.compareTo(BigDecimal.ZERO) <= 0 || rate.compareTo(TEN) >= 0) {
                return CouponCheckResult.unavailable("折扣券配置异常");
            }
            discount = origin.multiply(TEN.subtract(rate)).divide(TEN, 2, RoundingMode.HALF_UP);
            BigDecimal maxDiscount = coupon.getMaxDiscount();
            if (maxDiscount != null && maxDiscount.compareTo(BigDecimal.ZERO) > 0
                    && discount.compareTo(maxDiscount) > 0) {
                discount = maxDiscount.setScale(2, RoundingMode.HALF_UP);
            }
        } else {
            // 满减券(1) / 代金券(3) / 限时券(4)：直接取面值
            BigDecimal faceValue = coupon.getFaceValue();
            if (faceValue == null || faceValue.compareTo(BigDecimal.ZERO) <= 0) {
                return CouponCheckResult.unavailable("优惠券面值异常");
            }
            discount = faceValue.setScale(2, RoundingMode.HALF_UP);
        }

        if (discount.compareTo(BigDecimal.ZERO) <= 0) {
            return CouponCheckResult.unavailable("优惠金额为 0，无法使用");
        }

        // 优惠后至少支付 0.01 元
        BigDecimal maxAllow = origin.subtract(MIN_PAY_AMOUNT);
        if (discount.compareTo(maxAllow) > 0) {
            discount = maxAllow;
        }
        discount = discount.setScale(2, RoundingMode.HALF_UP);
        BigDecimal payAmount = origin.subtract(discount).setScale(2, RoundingMode.HALF_UP);
        return CouponCheckResult.ok(discount, payAmount);
    }

    /**
     * 适用范围判定：1-全场通用，2-指定电影，3-指定影院，4-指定场次
     */
    public static boolean scopeMatched(Coupon coupon, Long movieId, Long cinemaId, Long scheduleId) {
        Integer scopeType = coupon.getScopeType();
        if (scopeType == null || scopeType == 1) {
            return true;
        }
        String ids = coupon.getScopeIds();
        if (ids == null || ids.isBlank()) {
            return false;
        }
        Long target = switch (scopeType) {
            case 2 -> movieId;
            case 3 -> cinemaId;
            case 4 -> scheduleId;
            default -> null;
        };
        if (target == null) {
            return false;
        }
        String targetText = String.valueOf(target);
        return Arrays.stream(ids.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .anyMatch(targetText::equals);
    }

    /**
     * 计算领取后的过期时间：
     * valid_type=1 取券结束时间；valid_type=2 取领取时刻 + valid_days 天；
     * 若券自身设置了结束时间则不超过它
     */
    public static LocalDateTime calcExpireTime(Coupon coupon, LocalDateTime receiveTime) {
        LocalDateTime expire;
        if (coupon.getValidType() != null && coupon.getValidType() == 2
                && coupon.getValidDays() != null && coupon.getValidDays() > 0) {
            expire = receiveTime.plusDays(coupon.getValidDays());
        } else {
            expire = coupon.getEndTime();
        }
        if (coupon.getEndTime() != null && (expire == null || expire.isAfter(coupon.getEndTime()))) {
            expire = coupon.getEndTime();
        }
        return expire;
    }

    private static String userCouponStatusText(Integer status) {
        if (status == null) {
            return "优惠券状态异常";
        }
        return switch (status) {
            case 1 -> "优惠券已使用";
            case 2 -> "优惠券已过期";
            case 3 -> "优惠券已作废";
            default -> "优惠券不可用";
        };
    }

    private static String scopeText(Integer scopeType) {
        if (scopeType == null) {
            return "不适用于当前订单";
        }
        return switch (scopeType) {
            case 2 -> "仅限指定影片使用";
            case 3 -> "仅限指定影院使用";
            case 4 -> "仅限指定场次使用";
            default -> "不适用于当前订单";
        };
    }

    private static String plain(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString();
    }
}
