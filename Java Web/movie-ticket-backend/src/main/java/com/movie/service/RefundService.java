package com.movie.service;

import com.movie.common.PageResult;
import com.movie.dto.RefundApplyDTO;
import com.movie.entity.RefundRecord;
import com.movie.query.PageQuery;

/**
 * 退票与退款审核服务
 */
public interface RefundService {

    RefundRecord applyRefund(Long userId, RefundApplyDTO dto);

    RefundRecord auditRefund(Long refundId, Boolean approve, Long adminUserId);

    PageResult<RefundRecord> pageMyRefunds(Long userId, PageQuery query);

    PageResult<RefundRecord> pageAllRefunds(PageQuery query, Integer refundStatus);
}
