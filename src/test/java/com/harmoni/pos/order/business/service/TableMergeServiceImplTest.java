package com.harmoni.pos.order.business.service;

import com.harmoni.pos.order.business.service.menu.UserService;
import com.harmoni.pos.order.exception.BusinessBadRequestException;
import com.harmoni.pos.order.mapper.TableMergeMapper;
import com.harmoni.pos.order.model.Order;
import com.harmoni.pos.order.model.OrderStatus;
import com.harmoni.pos.order.model.dto.StoreDto;
import com.harmoni.pos.order.model.dto.UserDto;
import com.harmoni.pos.order.service.OrderService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.sql.Timestamp;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TableMergeServiceImplTest {

    private static final int STORE_ID = 5;

    @Mock
    private TableMergeMapper tableMergeMapper;

    @Mock
    private OrderService orderService;

    @Mock
    private UserService userService;

    @InjectMocks
    private TableMergeServiceImpl tableMergeService;

    @Test
    void mergeAllowsSourceWithPaidAndOpenOrders() {
        when(userService.getUserDetail("cashier")).thenReturn(userDto());
        when(orderService.selectIdsByTableNumbers(
                eq(STORE_ID), eq(List.of("2")), any(Timestamp.class), any(Timestamp.class)))
                .thenReturn(List.of(1, 2));
        when(orderService.selectByIds(List.of(1, 2))).thenReturn(List.of(
                new Order().setId(1).setStatus(OrderStatus.PAID),
                new Order().setId(2).setStatus(OrderStatus.CONFIRMED)));

        tableMergeService.merge("cashier", "2", "5");

        verify(tableMergeMapper).insertLink(any());
        verify(tableMergeMapper).insertEvent(any());
    }

    @Test
    void mergeRejectsSourceWithOnlyPaidOrders() {
        when(userService.getUserDetail("cashier")).thenReturn(userDto());
        when(orderService.selectIdsByTableNumbers(
                eq(STORE_ID), eq(List.of("2")), any(Timestamp.class), any(Timestamp.class)))
                .thenReturn(List.of(1));
        when(orderService.selectByIds(List.of(1))).thenReturn(List.of(
                new Order().setId(1).setStatus(OrderStatus.PAID)));

        assertThrows(BusinessBadRequestException.class,
                () -> tableMergeService.merge("cashier", "2", "5"));
    }

    private UserDto userDto() {
        return new UserDto().setStore(new StoreDto().setId(STORE_ID).setTimeZone("Asia/Jakarta"));
    }
}
