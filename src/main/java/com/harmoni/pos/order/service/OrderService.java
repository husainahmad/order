package com.harmoni.pos.order.service;

import com.harmoni.pos.order.model.Order;
import com.harmoni.pos.order.model.OrderDiscountUpdate;

import java.sql.Timestamp;
import java.util.Date;
import java.util.List;

public interface OrderService {
    String generateOrderNo(Order order);
    int deleteByPrimaryKey(Integer id);
    int insert(Order order);
    Order insertWithIdempotency(Order order, String idempotencyKey);
    void recordPaidEvent(Order order, Date paidAt, Integer brandId);
    Order selectByPrimaryKey(Integer id);
    List<Order> selectByIds(List<Integer> ids);
    Order selectByIdWithPayment(Integer id);
    Order findByIdempotencyKey(String idempotencyKey);
    List<Order> selectByStoreId(Integer storeId, Timestamp from, Timestamp until);

    List<Integer> selectIdsByTableNumber(Integer storeId, String tableNumber,
                                         Timestamp from, Timestamp until);

    List<Integer> selectIdsByTableNumbers(Integer storeId, List<String> tableNumbers,
                                          Timestamp from, Timestamp until);

    /**
     * One page of a store's orders, newest first.
     *
     * @param storeId  the store whose orders are wanted
     * @param from     start of the range, inclusive
     * @param until    end of the range, exclusive
     * @param beforeId return only orders older than this id; {@code null} for the first page
     * @param limit    the most orders to return
     * @param storeServiceTypesId filter to this store service type, or {@code null} for all
     * @return the page, each order carrying its lines, choices and payment
     */
    List<Order> selectByStoreIdPaged(Integer storeId, Timestamp from, Timestamp until,
                                     Integer beforeId, int limit, Integer storeServiceTypesId);
    int updateByPrimaryKey(Order order);
    int updateStatusByIds(List<Integer> ids, String status, Date updatedAt);
    int applyDiscounts(List<OrderDiscountUpdate> entries, Date updatedAt);
    int voidOrderById(Order order);
}