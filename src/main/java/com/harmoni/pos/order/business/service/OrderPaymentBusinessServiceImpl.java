package com.harmoni.pos.order.business.service;

import com.harmoni.pos.order.business.service.menu.MenuService;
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
import com.harmoni.pos.order.model.dto.TransactionEventPayload;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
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
@Slf4j
public class OrderPaymentBusinessServiceImpl implements OrderPaymentBusinessService {

    private final OrderService orderService;
    private final OrderPaymentService orderPaymentService;
    private final UserService userService;
    private final MenuService menuService;
    private final CustomerEventPublisher customerEventPublisher;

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
        Integer brandId = userDto.getStore().getChain() == null ? null
                : userDto.getStore().getChain().getBrandId();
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
            commitInventory(order, username);
            emitPaidEvent(order, now, brandId);
        }
        return orders;
    }

    /**
     * Writes the paid transaction to the outbox and attempts immediate delivery.
     * <p>
     * The outbox row is the reliability guard; the immediate attempt is what makes
     * a voucher earned on this payment available before the customer's next order.
     * A duplicate delivery is safe because the customer service is idempotent by
     * orderId.
     */
    private void emitPaidEvent(Order order, Date paidAt, Integer brandId) {
        orderService.recordPaidEvent(order, paidAt, brandId);
        String payload = TransactionEventPayload.toJson(order, paidAt, brandId);
        Runnable publish = () -> {
            try {
                customerEventPublisher.publish(payload);
            } catch (Exception e) {
                log.warn("Immediate customer event delivery failed for order {}: {}",
                        order.getId(), e.getMessage());
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    publish.run();
                }
            });
        } else {
            publish.run();
        }
    }

    /**
     * Commits the stock held by the confirmed order. A failure leaves the reservation
     * in place, so the stock stays held and can be retried without overselling.
     */
    private void commitInventory(Order order, String username) {
        if (order.getOrderNo() == null) {
            return;
        }
        try {
            menuService.commitInventory(order.getOrderNo(), username);
        } catch (RuntimeException e) {
            log.warn("Could not commit inventory for order {}: {}", order.getOrderNo(), e.getMessage());
        }
    }

    private BigDecimal amount(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
