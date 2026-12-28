package com.movie.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.movie.entity.OrderItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 订单明细表 Mapper
 */
@Mapper
public interface OrderItemMapper extends BaseMapper<OrderItem> {

    /**
     * 统计同一用户在同一场次中，针对指定座位已存在的有效订单明细数量
     * （用于防止同一用户重复提交相同座位）
     */
    Long countDuplicateSeats(@Param("userId") Long userId,
                             @Param("scheduleId") Long scheduleId,
                             @Param("seatIds") List<Long> seatIds);
}
