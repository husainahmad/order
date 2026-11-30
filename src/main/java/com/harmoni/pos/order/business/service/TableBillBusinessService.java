package com.harmoni.pos.order.business.service;

import com.harmoni.pos.order.model.Order;
import com.harmoni.pos.order.model.dto.TableDiscountDto;
import com.harmoni.pos.order.model.dto.TablePaymentDto;

import java.util.List;

public interface TableBillBusinessService {

    List<Order> payOrders(TablePaymentDto paymentDto, String username);

    List<Order> applyDiscount(TableDiscountDto discountDto, String username);
}
