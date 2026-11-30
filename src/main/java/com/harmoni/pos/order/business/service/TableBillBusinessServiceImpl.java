package com.harmoni.pos.order.business.service;

import com.harmoni.pos.order.business.service.menu.UserService;
import com.harmoni.pos.order.exception.BusinessBadRequestException;
import com.harmoni.pos.order.exception.BusinessNoContentRequestException;
import com.harmoni.pos.order.exception.BusinessUnAuthorizedRequestException;
import com.harmoni.pos.order.model.Order;
import com.harmoni.pos.order.model.OrderDiscountUpdate;
import com.harmoni.pos.order.model.OrderStatus;
import com.harmoni.pos.order.model.dto.TableDiscountDto;
import com.harmoni.pos.order.model.dto.TablePaymentDto;
import com.harmoni.pos.order.model.dto.UserDto;
import com.harmoni.pos.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static com.harmoni.pos.order.utils.DateTimeUtils.getDailyTimeRange;

@RequiredArgsConstructor
@Service("tableBillBusinessService")
public class TableBillBusinessServiceImpl implements TableBillBusinessService {

    private final OrderService orderService;
    private final OrderPaymentBusinessService orderPaymentBusinessService;
    private final UserService userService;

    @Override
    @Transactional(transactionManager = "transactionSQLTransactionManager")
    public List<Order> payOrders(TablePaymentDto paymentDto, String username) {
        if (paymentDto == null || paymentDto.getPaymentId() == null) {
            throw new BusinessBadRequestException("Payment method is required", null);
        }

        List<Order> orders = loadOrders(paymentDto.getTableNumber(), paymentDto.getOrderIds(), username);
        return orderPaymentBusinessService.processPayments(orders, paymentDto.getPaymentId(), username);
    }

    @Override
    @Transactional(transactionManager = "transactionSQLTransactionManager")
    public List<Order> applyDiscount(TableDiscountDto discountDto, String username) {
        if (discountDto == null || discountDto.getDiscountTotal() == null) {
            throw new BusinessBadRequestException("Discount amount is required", null);
        }

        BigDecimal requested = BigDecimal.valueOf(discountDto.getDiscountTotal());
        if (requested.signum() < 0) {
            throw new BusinessBadRequestException("Discount cannot be negative", null);
        }

        List<Order> orders = loadOrders(discountDto.getTableNumber(), discountDto.getOrderIds(), username);
        BigDecimal currentTotal = orders.stream()
                .map(order -> amount(order.getGrandTotal()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (currentTotal.signum() <= 0 || requested.compareTo(currentTotal) > 0) {
            throw new BusinessBadRequestException("Invalid discount amount", null);
        }
        for (Order order : orders) {
            if (order.getStatus() == OrderStatus.PAID || order.getStatus() == OrderStatus.VOID) {
                throw new BusinessBadRequestException("Paid or void orders cannot be discounted", null);
            }
        }

        List<OrderDiscountUpdate> entries = new ArrayList<>();
        BigDecimal remaining = requested;
        for (int index = 0; index < orders.size(); index++) {
            Order order = orders.get(index);
            BigDecimal orderTotal = amount(order.getGrandTotal());
            BigDecimal share = index == orders.size() - 1
                    ? remaining
                    : requested.multiply(orderTotal)
                        .divide(currentTotal, 2, RoundingMode.HALF_UP)
                        .min(remaining);
            remaining = remaining.subtract(share);

            BigDecimal discountTotal = amount(order.getDiscountTotal()).add(share);
            BigDecimal grandTotal = orderTotal.subtract(share).max(BigDecimal.ZERO);
            order.setDiscountTotal(discountTotal);
            order.setGrandTotal(grandTotal);
            entries.add(new OrderDiscountUpdate()
                    .setId(order.getId())
                    .setDiscountTotal(discountTotal)
                    .setGrandTotal(grandTotal));
        }

        orderService.applyDiscounts(entries, new Date(System.currentTimeMillis()));
        return orders;
    }

    private List<Order> loadOrders(String tableNumber, List<Integer> requestedIds, String username) {
        if (tableNumber == null || tableNumber.isBlank()) {
            throw new BusinessBadRequestException("Table number is required", null);
        }

        UserDto userDto = userService.getUserDetail(username);
        Integer storeId = userDto.getStore().getId();
        ZoneId zoneId = ZoneId.of(userDto.getStore().getTimeZone());
        Timestamp[] dailyRange = getDailyTimeRange(zoneId);

        Set<Integer> ids = new LinkedHashSet<>(
                orderService.selectIdsByTableNumber(storeId, tableNumber, dailyRange[0], dailyRange[1]));
        if (requestedIds != null && !requestedIds.isEmpty()) {
            ids.retainAll(new LinkedHashSet<>(requestedIds));
        }
        if (ids.isEmpty()) {
            throw new BusinessNoContentRequestException(
                    BusinessNoContentRequestException.NO_CONTENT, null);
        }

        List<Order> orders = orderService.selectByIds(new ArrayList<>(ids));
        for (Order order : orders) {
            if (!storeId.equals(order.getStoreId())) {
                throw new BusinessUnAuthorizedRequestException(
                        BusinessUnAuthorizedRequestException.UN_AUTHORIZED, null);
            }
        }
        if (orders.isEmpty()) {
            throw new BusinessNoContentRequestException(
                    BusinessNoContentRequestException.NO_CONTENT, null);
        }
        return orders;
    }

    private BigDecimal amount(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
