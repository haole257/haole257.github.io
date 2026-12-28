package com.movie.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.movie.entity.RefundRecord;
import org.apache.ibatis.annotations.Mapper;

/**
 * 退款记录表 Mapper
 */
@Mapper
public interface RefundRecordMapper extends BaseMapper<RefundRecord> {
}
