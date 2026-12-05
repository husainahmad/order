package com.harmoni.pos.order.business.service;

import com.harmoni.pos.order.business.service.menu.UserService;
import com.harmoni.pos.order.exception.BusinessUnAuthorizedRequestException;
import com.harmoni.pos.order.model.Order;
import com.harmoni.pos.order.model.OrderDiscountUpdate;
import com.harmoni.pos.order.model.OrderStatus;
import com.harmoni.pos.order.model.TableMergeGroup;
import com.harmoni.pos.order.model.dto.StoreDto;
import com.harmoni.pos.order.model.dto.TableDiscountDto;
import com.harmoni.pos.order.model.dto.TablePaymentDto;
import com.harmoni.pos.order.model.dto.UserDto;
import com.harmoni.pos.order.service.OrderService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TableBillBusinessServiceImplTest {

    @Mock
    private OrderService orderService;

    @Mock
    private OrderPaymentBusinessService orderPaymentBusinessService;

    @Mock
    private UserService userService;

    @Mock
    private TableMergeService tableMergeService;

    @InjectMocks
    private TableBillBusinessServiceImpl tableBillBusinessService;

    @Test
    void payOrders_whenNoOrderIds_shouldPayEveryTableOrder() {
        String username = "cashier";
        TablePaymentDto dto = new TablePaymentDto();
        dto.setTableNumber("3");
        dto.setPaymentId(1);

        mockUser(username);
        mockTableOrderIds(username, 5, List.of(1, 2));
        when(orderService.selectByIds(List.of(1, 2))).thenReturn(List.of(order(1, "100"), order(2, "50")));
        when(orderPaymentBusinessService.processPayments(anyList(), eq(1), eq(username)))
                .thenAnswer(invocation -> {
                    List<Order> orders = invocation.getArgument(0);
                    orders.forEach(order -> order.setStatus(OrderStatus.PAID));
                    return orders;
                });

        List<Order> result = tableBillBusinessService.payOrders(dto, username);

        assertEquals(2, result.size());
        result.forEach(order -> assertEquals(OrderStatus.PAID, order.getStatus()));
        verify(orderService).selectByIds(List.of(1, 2));
        verify(orderPaymentBusinessService).processPayments(anyList(), eq(1), eq(username));
    }

    @Test
    void payOrders_whenOrderIdsProvided_shouldPayOnlyThoseOrders() {
        String username = "cashier";
        TablePaymentDto dto = new TablePaymentDto();
        dto.setTableNumber("3");
        dto.setPaymentId(2);
        dto.setOrderIds(List.of(2));

        mockUser(username);
        mockTableOrderIds(username, 5, List.of(1, 2));
        when(orderService.selectByIds(List.of(2))).thenReturn(List.of(order(2, "50")));
        when(orderPaymentBusinessService.processPayments(anyList(), eq(2), eq(username)))
                .thenReturn(List.of(paidOrder(2, "50")));

        List<Order> result = tableBillBusinessService.payOrders(dto, username);

        assertEquals(1, result.size());
        assertEquals(2, result.get(0).getId().intValue());
        verify(orderService).selectByIds(List.of(2));
        verify(orderPaymentBusinessService).processPayments(anyList(), eq(2), eq(username));
    }

    @Test
    void applyDiscount_shouldDistributeAmountAcrossOrders() {
        String username = "cashier";
        TableDiscountDto dto = new TableDiscountDto();
        dto.setTableNumber("3");
        dto.setDiscountTotal(30.0);

        mockUser(username);
        mockTableOrderIds(username, 5, List.of(1, 2));
        when(orderService.selectByIds(List.of(1, 2))).thenReturn(List.of(order(1, "100"), order(2, "50")));

        List<Order> result = tableBillBusinessService.applyDiscount(dto, username);

        assertEquals(0, BigDecimal.valueOf(20).compareTo(result.get(0).getDiscountTotal()));
        assertEquals(0, BigDecimal.valueOf(80).compareTo(result.get(0).getGrandTotal()));
        assertEquals(0, BigDecimal.valueOf(10).compareTo(result.get(1).getDiscountTotal()));
        assertEquals(0, BigDecimal.valueOf(40).compareTo(result.get(1).getGrandTotal()));

        ArgumentCaptor<List<OrderDiscountUpdate>> entries = ArgumentCaptor.forClass(List.class);
        verify(orderService).applyDiscounts(entries.capture(), any());
        assertEquals(2, entries.getValue().size());
        assertEquals(0, BigDecimal.valueOf(20).compareTo(entries.getValue().get(0).getDiscountTotal()));
        assertEquals(0, BigDecimal.valueOf(10).compareTo(entries.getValue().get(1).getDiscountTotal()));
        verify(orderPaymentBusinessService, never()).processPayments(anyList(), any(), anyString());
    }

    @Test
    void payOrders_whenStoreMismatch_shouldThrowUnauthorized() {
        String username = "cashier";
        TablePaymentDto dto = new TablePaymentDto();
        dto.setTableNumber("3");
        dto.setPaymentId(1);

        when(userService.getUserDetail(username)).thenReturn(
                new UserDto().setStore(new StoreDto().setId(9).setTimeZone("Asia/Jakarta")));
        when(tableMergeService.resolveGroup(9, "3")).thenReturn(group("3"));
        when(orderService.selectIdsByTableNumbers(eq(9), eq(List.of("3")), any(Timestamp.class), any(Timestamp.class)))
                .thenReturn(List.of(1));
        when(orderService.selectByIds(List.of(1))).thenReturn(List.of(order(1, "100").setStoreId(5)));

        assertThrows(BusinessUnAuthorizedRequestException.class,
                () -> tableBillBusinessService.payOrders(dto, username));

        verify(orderPaymentBusinessService, never()).processPayments(anyList(), any(), anyString());
        verify(orderService, never()).applyDiscounts(anyList(), any());
    }

    private void mockUser(String username) {
        when(userService.getUserDetail(username)).thenReturn(
                new UserDto().setStore(new StoreDto().setId(5).setTimeZone("Asia/Jakarta")));
    }

    private void mockTableOrderIds(String username, int storeId, List<Integer> ids) {
        when(tableMergeService.resolveGroup(storeId, "3")).thenReturn(group("3"));
        when(orderService.selectIdsByTableNumbers(eq(storeId), eq(List.of("3")), any(Timestamp.class), any(Timestamp.class)))
                .thenReturn(ids);
    }

    private TableMergeGroup group(String tableNumber) {
        return new TableMergeGroup()
                .setMasterTableNumber(tableNumber)
                .setMemberTableNumbers(List.of())
                .setTableNumbers(List.of(tableNumber));
    }

    private Order paidOrder(int id, String total) {
        return order(id, total).setStatus(OrderStatus.PAID);
    }

    private Order order(int id, String total) {
        return new Order()
                .setId(id)
                .setStoreId(5)
                .setTableNumber("3")
                .setStatus(OrderStatus.CONFIRMED)
                .setSubTotal(new BigDecimal(total))
                .setDiscountTotal(BigDecimal.ZERO)
                .setGrandTotal(new BigDecimal(total));
    }
}
