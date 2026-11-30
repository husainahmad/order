package com.harmoni.pos.order.service;

import com.harmoni.pos.order.model.OrderPayment;

import java.util.List;

public interface OrderPaymentService {
    int deleteByPrimaryKey(Integer id);
    int insert(OrderPayment orderPayment);
    int insertForOrders(List<OrderPayment> rows);
    OrderPayment selectByPrimaryKey(Integer id);
    int updateByPrimaryKey(OrderPayment orderPayment);

}