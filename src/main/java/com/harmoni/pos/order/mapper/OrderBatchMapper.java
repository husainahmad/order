package com.harmoni.pos.order.mapper;

import com.harmoni.pos.order.model.OrderBatch;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface OrderBatchMapper {

    int insert(OrderBatch orderBatch);

    List<OrderBatch> selectByOrderId(Integer orderId);

    List<OrderBatch> selectByOrderIds(@Param("orderIds") List<Integer> orderIds);

    OrderBatch selectByIdempotencyKey(@Param("orderId") Integer orderId,
                                      @Param("idempotencyKey") String idempotencyKey);

    int voidByOrderId(@Param("orderId") Integer orderId, @Param("status") String status);
}
