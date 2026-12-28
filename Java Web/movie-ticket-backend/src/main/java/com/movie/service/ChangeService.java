package com.movie.service;

import com.movie.common.PageResult;
import com.movie.dto.ChangeApplyDTO;
import com.movie.vo.ChangeVO;

import java.util.List;
import java.util.Map;

/**
 * 订单改签服务（V2 schedule_change 表）
 */
public interface ChangeService {

    /** 查询某订单可改签的场次与余座 */
    List<Map<String, Object>> getChangeableSchedules(String orderNo);

    /** 同事务完成释放旧座、锁定新座、更新订单明细/电子票与写改签记录 */
    ChangeVO applyChange(ChangeApplyDTO dto);

    PageResult<ChangeVO> pageMyChanges(Integer pageNum, Integer pageSize);

    PageResult<ChangeVO> pageAdminChanges(String keyword, Long userId, Integer payStatus,
                                          Integer pageNum, Integer pageSize);

    /** 管理员结算改签差额（补差价或退差价） */
    ChangeVO settleChange(Long id, Boolean approve);

    Map<String, Object> getStats();
}
