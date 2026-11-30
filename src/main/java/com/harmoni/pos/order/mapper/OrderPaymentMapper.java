package com.harmoni.pos.order.mapper;

import com.harmoni.pos.order.model.OrderPayment;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface OrderPaymentMapper {

    int deleteByPrimaryKey(Integer id);
    int insert(OrderPayment row);
    int insertForOrders(@Param("payments") List<OrderPayment> rows);
    OrderPayment selectByPrimaryKey(Integer id);
    int updateByPrimaryKey(OrderPayment row);

}