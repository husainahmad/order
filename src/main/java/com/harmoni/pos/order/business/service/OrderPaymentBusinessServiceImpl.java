package com.harmoni.pos.order.business.service;

import com.harmoni.pos.order.business.service.menu.UserService;
import com.harmoni.pos.order.exception.BusinessBadRequestException;
import com.harmoni.pos.order.exception.BusinessUnAuthorizedRequestException;
import com.harmoni.pos.order.model.Order;
import com.harmoni.pos.order.model.OrderPayment;
import com.harmoni.pos.order.model.OrderStatus;
import com.harmoni.pos.order.model.dto.OrderPaymentDto;
import com.harmoni.pos.order.model.dto.UserDto;
import com.harmoni.pos.order.service.OrderPaymentService;
import com.harmoni.pos.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * Implementation of {@link OrderPaymentBusinessService} that handles
 * business logic related to processing order payments.
 */
@RequiredArgsConstructor
@Service("orderPaymentBusinessService")
public class OrderPaymentBusinessServiceImpl implements OrderPaymentBusinessService {

    private final OrderService orderService;
    private final OrderPaymentService orderPaymentService;
    private final UserService userService;

    @Override
    @Transactional(transactionManager = "transactionSQLTransactionManager")
    public Order processPayment(OrderPaymentDto paymentDto, String username) {
        Order order = orderService.selectByPrimaryKey(paymentDto.getOrderId());
        return processPayments(List.of(order), paymentDto.getPaymentId(), username).get(0);
    }

    @Override
    @Transactional(transactionManager = "transactionSQLTransactionManager")
    public List<Order> processPayments(List<Order> orders, Integer paymentId, String username) {
        if (orders == null || orders.isEmpty()) {
            return List.of();
        }
        if (paymentId == null) {
            throw new BusinessBadRequestException("Payment method is required", null);
        }

        UserDto userDto = userService.getUserDetail(username);
        Integer storeId = userDto.getStore().getId();
        List<Order> payable = new ArrayList<>();
        for (Order order : orders) {
            if (!storeId.equals(order.getStoreId())) {
                throw new BusinessUnAuthorizedRequestException(
                        BusinessUnAuthorizedRequestException.UN_AUTHORIZED, null);
            }
            if (order.getStatus() == OrderStatus.PAID) {
                continue;
            }
            if (order.getStatus() == OrderStatus.VOID) {
                throw new BusinessBadRequestException("Void orders cannot be paid", null);
            }
            payable.add(order);
        }
        if (payable.isEmpty()) {
            return orders;
        }

        Date now = new Date(System.currentTimeMillis());
        orderService.updateStatusByIds(
                payable.stream().map(Order::getId).toList(),
                OrderStatus.PAID.name(),
                now);

        List<OrderPayment> payments = payable.stream()
                .map(order -> new OrderPayment()
                        .setOrderId(order.getId())
                        .setPaymentId(paymentId)
                        .setAmount(amount(order.getGrandTotal()))
                        .setCreatedAt(now)
                        .setUpdatedAt(now))
                .toList();
        orderPaymentService.insertForOrders(payments);

        for (int index = 0; index < payable.size(); index++) {
            Order order = payable.get(index);
            order.setStatus(OrderStatus.PAID);
            order.setUpdatedAt(now);
            order.setOrderPayment(payments.get(index));
        }
        return orders;
    }

    private BigDecimal amount(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
