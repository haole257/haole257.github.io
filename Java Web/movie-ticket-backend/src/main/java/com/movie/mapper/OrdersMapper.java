package com.movie.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.movie.entity.Orders;
import org.apache.ibatis.annotations.Mapper;

/**
 * 订单主表 Mapper
 */
@Mapper
public interface OrdersMapper extends BaseMapper<Orders> {
}
