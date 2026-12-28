package com.movie.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.movie.entity.Coupon;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 优惠券定义 Mapper
 */
@Mapper
public interface CouponMapper extends BaseMapper<Coupon> {

    /**
     * 条件递增已领取数量，防并发超发：
     * 仅当券处于发放中、未删除、在领取窗口内且未达总量时成功（返回 1），否则返回 0
     */
    int incrReceivedCount(@Param("couponId") Long couponId);
}
