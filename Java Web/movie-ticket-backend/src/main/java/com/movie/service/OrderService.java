package com.movie.service;

import com.movie.common.PageResult;
import com.movie.dto.CreateOrderDTO;
import com.movie.query.PageQuery;
import com.movie.vo.OrderVO;

/**
 * 订单服务
 */
public interface OrderService {

    OrderVO createOrder(Long userId, CreateOrderDTO dto);

    PageResult<OrderVO> pageMyOrders(Long userId, PageQuery query, Integer orderStatus);

    PageResult<OrderVO> pageAllOrders(PageQuery query, Integer orderStatus);

    OrderVO getOrderDetail(Long userId, String orderNo, boolean admin);

    void cancelOrderByUser(Long userId, String orderNo);

    int cancelExpiredOrders();
}
