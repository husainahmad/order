package com.harmoni.pos.order.service;

import com.harmoni.pos.order.model.OrderBatch;

import java.util.List;

public interface OrderBatchService {

    OrderBatch insert(OrderBatch orderBatch);

    List<OrderBatch> selectByOrderId(Integer orderId);

    List<OrderBatch> selectByOrderIds(List<Integer> orderIds);

    OrderBatch findByIdempotencyKey(Integer orderId, String idempotencyKey);

    OrderBatch insertWithIdempotency(OrderBatch orderBatch, String idempotencyKey);

    int voidByOrderId(Integer orderId);
}
