package com.harmoni.pos.order.service;

import com.harmoni.pos.order.mapper.OrderBatchMapper;
import com.harmoni.pos.order.model.OrderBatch;
import com.harmoni.pos.order.model.OrderStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@RequiredArgsConstructor
@Service("orderBatchService")
public class OrderBatchServiceImpl implements OrderBatchService {

    private final OrderBatchMapper orderBatchMapper;

    @Override
    public OrderBatch insert(OrderBatch orderBatch) {
        orderBatchMapper.insert(orderBatch);
        return orderBatch;
    }

    @Override
    public List<OrderBatch> selectByOrderId(Integer orderId) {
        return orderBatchMapper.selectByOrderId(orderId);
    }

    @Override
    public List<OrderBatch> selectByOrderIds(List<Integer> orderIds) {
        return orderBatchMapper.selectByOrderIds(orderIds);
    }

    @Override
    public OrderBatch findByIdempotencyKey(Integer orderId, String idempotencyKey) {
        if (orderId == null || idempotencyKey == null || idempotencyKey.isBlank()) {
            return null;
        }
        return orderBatchMapper.selectByIdempotencyKey(orderId, idempotencyKey);
    }

    @Override
    @Transactional(transactionManager = "transactionSQLTransactionManager")
    public OrderBatch insertWithIdempotency(OrderBatch orderBatch, String idempotencyKey) {
        OrderBatch existing = findByIdempotencyKey(orderBatch.getOrderId(), idempotencyKey);
        if (existing != null) {
            return existing;
        }
        orderBatch.setIdempotencyKey(idempotencyKey);
        try {
            return insert(orderBatch);
        } catch (DuplicateKeyException e) {
            OrderBatch winner = findByIdempotencyKey(orderBatch.getOrderId(), idempotencyKey);
            if (winner != null) {
                return winner;
            }
            throw e;
        }
    }

    @Override
    public int voidByOrderId(Integer orderId) {
        return orderBatchMapper.voidByOrderId(orderId, OrderStatus.VOID.name());
    }
}
