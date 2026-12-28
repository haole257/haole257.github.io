package com.movie.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.movie.entity.UserCoupon;
import com.movie.vo.CouponStatsVO;
import com.movie.vo.UserCouponVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 用户优惠券（券包）Mapper
 */
@Mapper
public interface UserCouponMapper extends BaseMapper<UserCoupon> {

    /**
     * 下单核销：CAS 将未使用券置为已使用并绑定订单号（返回 0 表示券已被占用/状态变化）
     */
    int consumeById(@Param("id") Long id, @Param("userId") Long userId, @Param("orderNo") String orderNo);

    /**
     * 订单取消 / 超时退回：将绑定该订单的已使用券恢复为未使用并清空订单号与使用时间
     */
    int releaseByOrderNo(@Param("orderNo") String orderNo);

    /**
     * 懒过期：将指定用户已过期的未使用券批量置为已过期
     */
    int expireForUser(@Param("userId") Long userId);

    /**
     * 我的券包（联 coupon 表，status 可选）
     */
    List<UserCouponVO> selectMyCoupons(@Param("userId") Long userId, @Param("status") Integer status);

    /**
     * 用户当前可用的未使用券（status=0 且未过期，联 coupon 表）
     */
    List<UserCouponVO> selectUsableCoupons(@Param("userId") Long userId);

    /**
     * 单张券的领取 / 使用统计
     */
    CouponStatsVO selectStats(@Param("couponId") Long couponId);

    /**
     * 指定用户对指定券的已领数量（含各状态，不含逻辑删除）
     */
    int countClaimed(@Param("userId") Long userId, @Param("couponId") Long couponId);
}
