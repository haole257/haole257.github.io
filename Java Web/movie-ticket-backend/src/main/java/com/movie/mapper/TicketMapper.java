package com.movie.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.movie.entity.Ticket;
import org.apache.ibatis.annotations.Mapper;

/**
 * 电子票表 Mapper
 */
@Mapper
public interface TicketMapper extends BaseMapper<Ticket> {
}
