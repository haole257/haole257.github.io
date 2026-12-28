package com.movie.utils;

import com.movie.entity.Coupon;
import com.movie.entity.UserCoupon;
import com.movie.vo.CouponCheckResult;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 优惠券试算纯函数单元测试（不依赖数据库与 Spring 容器）
 */
class CouponCalculatorTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 23, 12, 0, 0);

    // ---------------- 构造辅助 ----------------

    private Coupon coupon(int type, String faceValue, String rate, String minAmount, String maxDiscount) {
        Coupon c = new Coupon();
        c.setId(1L);
        c.setName("测试券");
        c.setCouponType(type);
        c.setFaceValue(new BigDecimal(faceValue));
        c.setDiscountRate(rate == null ? null : new BigDecimal(rate));
        c.setMinAmount(new BigDecimal(minAmount));
        c.setMaxDiscount(maxDiscount == null ? null : new BigDecimal(maxDiscount));
        c.setScopeType(1);
        c.setValidType(1);
        c.setStartTime(NOW.minusDays(1));
        c.setEndTime(NOW.plusDays(30));
        c.setStatus(1);
        c.setDeleted(0);
        return c;
    }

    private UserCoupon userCoupon(int status, LocalDateTime expireTime) {
        UserCoupon uc = new UserCoupon();
        uc.setId(100L);
        uc.setUserId(2L);
        uc.setCouponId(1L);
        uc.setStatus(status);
        uc.setExpireTime(expireTime);
        uc.setDeleted(0);
        return uc;
    }

    private CouponCheckResult check(Coupon c, UserCoupon uc, String originalAmount, Long movieId) {
        return CouponCalculator.check(c, uc, new BigDecimal(originalAmount), movieId, 1L, 11L, NOW);
    }

    // ---------------- 满减券 ----------------

    @Test
    void fullReductionMatched() {
        Coupon c = coupon(1, "10.00", null, "50.00", null);
        CouponCheckResult r = check(c, userCoupon(0, NOW.plusDays(10)), "60.00", 1L);
        Assertions.assertTrue(r.isAvailable());
        Assertions.assertEquals(new BigDecimal("10.00"), r.getDiscount());
        Assertions.assertEquals(new BigDecimal("50.00"), r.getPayAmount());
    }

    @Test
    void fullReductionBelowThreshold() {
        Coupon c = coupon(1, "10.00", null, "50.00", null);
        CouponCheckResult r = check(c, userCoupon(0, NOW.plusDays(10)), "49.90", 1L);
        Assertions.assertFalse(r.isAvailable());
        Assertions.assertEquals("订单满 50 元可用", r.getReason());
        Assertions.assertEquals(BigDecimal.ZERO, r.getDiscount());
    }

    // ---------------- 折扣券 ----------------

    @Test
    void discountCouponNormal() {
        Coupon c = coupon(2, "0.00", "8.50", "30.00", "30.00");
        CouponCheckResult r = check(c, userCoupon(0, NOW.plusDays(10)), "100.00", 1L);
        Assertions.assertTrue(r.isAvailable());
        // 100 × (10 - 8.5) / 10 = 15.00
        Assertions.assertEquals(new BigDecimal("15.00"), r.getDiscount());
        Assertions.assertEquals(new BigDecimal("85.00"), r.getPayAmount());
    }

    @Test
    void discountCouponCappedByMaxDiscount() {
        Coupon c = coupon(2, "0.00", "8.50", "30.00", "30.00");
        CouponCheckResult r = check(c, userCoupon(0, NOW.plusDays(10)), "300.00", 1L);
        Assertions.assertTrue(r.isAvailable());
        // 折扣 45.00 受上限 30.00 约束
        Assertions.assertEquals(new BigDecimal("30.00"), r.getDiscount());
        Assertions.assertEquals(new BigDecimal("270.00"), r.getPayAmount());
    }

    @Test
    void discountCouponInvalidRate() {
        Coupon c = coupon(2, "0.00", "10.00", "0.00", null);
        c.setDiscountRate(new BigDecimal("10.00"));
        CouponCheckResult r = check(c, userCoupon(0, NOW.plusDays(10)), "100.00", 1L);
        Assertions.assertFalse(r.isAvailable());
        Assertions.assertEquals("折扣券配置异常", r.getReason());
    }

    // ---------------- 代金券 / 限时券 / 封顶 ----------------

    @Test
    void voucherCappedToMinPayAmount() {
        Coupon c = coupon(3, "20.00", null, "0.00", null);
        CouponCheckResult r = check(c, userCoupon(0, NOW.plusDays(10)), "10.00", 1L);
        Assertions.assertTrue(r.isAvailable());
        // 最多抵扣到 0.01 元
        Assertions.assertEquals(new BigDecimal("9.99"), r.getDiscount());
        Assertions.assertEquals(new BigDecimal("0.01"), r.getPayAmount());
    }

    @Test
    void faceValueLargeThanOrderKeepsOneCent() {
        Coupon c = coupon(1, "100.00", null, "50.00", null);
        CouponCheckResult r = check(c, userCoupon(0, NOW.plusDays(10)), "100.00", 1L);
        Assertions.assertTrue(r.isAvailable());
        Assertions.assertEquals(new BigDecimal("99.99"), r.getDiscount());
        Assertions.assertEquals(new BigDecimal("0.01"), r.getPayAmount());
    }

    @Test
    void timeLimitedCouponWindow() {
        Coupon c = coupon(4, "15.00", null, "60.00", null);
        // 限时券结束时间已过
        c.setEndTime(NOW.minusMinutes(1));
        CouponCheckResult r = check(c, userCoupon(0, NOW.plusDays(10)), "60.00", 1L);
        Assertions.assertFalse(r.isAvailable());
        Assertions.assertEquals("优惠券已过有效期", r.getReason());

        Coupon ok = coupon(4, "15.00", null, "60.00", null);
        CouponCheckResult r2 = check(ok, userCoupon(0, NOW.plusDays(10)), "60.00", 1L);
        Assertions.assertTrue(r2.isAvailable());
        Assertions.assertEquals(new BigDecimal("15.00"), r2.getDiscount());
        Assertions.assertEquals(new BigDecimal("45.00"), r2.getPayAmount());
    }

    // ---------------- 适用范围 ----------------

    @Test
    void movieScopeMatchedAndMismatched() {
        Coupon c = coupon(1, "12.00", null, "40.00", null);
        c.setScopeType(2);
        c.setScopeIds("1");
        Assertions.assertTrue(check(c, userCoupon(0, NOW.plusDays(10)), "80.00", 1L).isAvailable());

        CouponCheckResult mismatch = check(c, userCoupon(0, NOW.plusDays(10)), "80.00", 2L);
        Assertions.assertFalse(mismatch.isAvailable());
        Assertions.assertEquals("仅限指定影片使用", mismatch.getReason());
    }

    @Test
    void cinemaAndScheduleScope() {
        Coupon c = coupon(3, "5.00", null, "0.00", null);
        c.setScopeType(3);
        c.setScopeIds("2, 1");
        Assertions.assertTrue(CouponCalculator.check(c, userCoupon(0, NOW.plusDays(1)),
                new BigDecimal("30.00"), 9L, 1L, 99L, NOW).isAvailable());
        Assertions.assertFalse(CouponCalculator.check(c, userCoupon(0, NOW.plusDays(1)),
                new BigDecimal("30.00"), 9L, 3L, 99L, NOW).isAvailable());

        c.setScopeType(4);
        c.setScopeIds("11");
        Assertions.assertTrue(CouponCalculator.check(c, userCoupon(0, NOW.plusDays(1)),
                new BigDecimal("30.00"), 9L, 1L, 11L, NOW).isAvailable());
        Assertions.assertFalse(CouponCalculator.check(c, userCoupon(0, NOW.plusDays(1)),
                new BigDecimal("30.00"), 9L, 1L, 12L, NOW).isAvailable());
    }

    // ---------------- 状态 / 有效期 / 异常入参 ----------------

    @Test
    void userCouponStatusRejected() {
        Coupon c = coupon(1, "10.00", null, "0.00", null);
        Assertions.assertEquals("优惠券已使用",
                check(c, userCoupon(1, NOW.plusDays(1)), "50.00", 1L).getReason());
        Assertions.assertEquals("优惠券已过期",
                check(c, userCoupon(2, NOW.plusDays(1)), "50.00", 1L).getReason());
        Assertions.assertEquals("优惠券已作废",
                check(c, userCoupon(3, NOW.plusDays(1)), "50.00", 1L).getReason());
    }

    @Test
    void expireTimeAndCouponStatus() {
        Coupon c = coupon(1, "10.00", null, "0.00", null);
        CouponCheckResult expired = check(c, userCoupon(0, NOW.minusSeconds(1)), "50.00", 1L);
        Assertions.assertFalse(expired.isAvailable());
        Assertions.assertEquals("优惠券已过期", expired.getReason());

        Coupon ended = coupon(1, "10.00", null, "0.00", null);
        ended.setStatus(3);
        Assertions.assertEquals("优惠券活动已结束",
                check(ended, userCoupon(0, NOW.plusDays(1)), "50.00", 1L).getReason());
    }

    @Test
    void nullAndTooSmallOrder() {
        Coupon c = coupon(1, "10.00", null, "0.00", null);
        Assertions.assertFalse(check(null, userCoupon(0, NOW.plusDays(1)), "50.00", 1L).isAvailable());
        Assertions.assertFalse(check(c, null, "50.00", 1L).isAvailable());

        CouponCheckResult small = check(c, userCoupon(0, NOW.plusDays(1)), "0.01", 1L);
        Assertions.assertFalse(small.isAvailable());
        Assertions.assertEquals("订单金额过低，无法使用优惠券", small.getReason());
    }

    // ---------------- 过期时间计算 ----------------

    @Test
    void calcExpireTime() {
        Coupon fixed = coupon(1, "10.00", null, "0.00", null);
        fixed.setValidType(1);
        Assertions.assertEquals(fixed.getEndTime(), CouponCalculator.calcExpireTime(fixed, NOW));

        Coupon days = coupon(1, "10.00", null, "0.00", null);
        days.setValidType(2);
        days.setValidDays(7);
        days.setEndTime(NOW.plusDays(30));
        Assertions.assertEquals(NOW.plusDays(7), CouponCalculator.calcExpireTime(days, NOW));

        // 领取后 N 天超过券结束时间时，取券结束时间
        days.setEndTime(NOW.plusDays(3));
        Assertions.assertEquals(NOW.plusDays(3), CouponCalculator.calcExpireTime(days, NOW));
    }
}
