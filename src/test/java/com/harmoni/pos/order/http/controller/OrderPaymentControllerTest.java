package com.harmoni.pos.order.http.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.harmoni.pos.order.business.service.OrderPaymentBusinessService;
import com.harmoni.pos.order.business.service.TableBillBusinessService;
import com.harmoni.pos.order.model.Order;
import com.harmoni.pos.order.model.OrderPayment;
import com.harmoni.pos.order.model.OrderStatus;
import com.harmoni.pos.order.model.dto.OrderPaymentDto;
import com.harmoni.pos.order.model.dto.TableDiscountDto;
import com.harmoni.pos.order.model.dto.TablePaymentDto;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(OrderPaymentController.class)
@AutoConfigureMockMvc(addFilters = false)
class OrderPaymentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private OrderPaymentBusinessService orderPaymentBusinessService;

    @MockBean
    private TableBillBusinessService tableBillBusinessService;

    @Test
    void payOrder_shouldReturn201() throws Exception {
        var paymentDto = new OrderPaymentDto();
        paymentDto.setOrderId(1);
        paymentDto.setPaymentId(2);

        var orderPayment = new OrderPayment()
                .setId(1)
                .setOrderId(1)
                .setPaymentId(2)
                .setAmount(BigDecimal.valueOf(200));

        var order = new Order()
                .setId(1)
                .setStatus(OrderStatus.PAID)
                .setGrandTotal(BigDecimal.valueOf(200))
                .setOrderPayment(orderPayment);

        when(orderPaymentBusinessService.processPayment(any(OrderPaymentDto.class), anyString()))
                .thenReturn(order);

        mockMvc.perform(put("/api/v1/order")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Username", "test-user")
                        .content(objectMapper.writeValueAsString(paymentDto)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.id").value(1))
                .andExpect(jsonPath("$.data.status").value("PAID"))
                .andExpect(jsonPath("$.data.orderPayment.id").value(1))
                .andExpect(jsonPath("$.data.orderPayment.amount").value(200));
    }

    @Test
    void payOrder_whenMalformedJson_shouldReturn400() throws Exception {
        mockMvc.perform(put("/api/v1/order")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Username", "test-user")
                        .content("not a valid json"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void payTableOrders_shouldReturn201() throws Exception {
        TablePaymentDto dto = new TablePaymentDto();
        dto.setTableNumber("3");
        dto.setPaymentId(1);

        when(tableBillBusinessService.payOrders(any(TablePaymentDto.class), anyString()))
                .thenReturn(List.of(new Order().setId(1).setStatus(OrderStatus.PAID)));

        mockMvc.perform(put("/api/v1/order/table/pay")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Username", "test-user")
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data[0].id").value(1))
                .andExpect(jsonPath("$.data[0].status").value("PAID"));
    }

    @Test
    void applyTableDiscount_shouldReturn201() throws Exception {
        TableDiscountDto dto = new TableDiscountDto();
        dto.setTableNumber("3");
        dto.setDiscountTotal(10.0);

        when(tableBillBusinessService.applyDiscount(any(TableDiscountDto.class), anyString()))
                .thenReturn(List.of(new Order().setId(1).setDiscountTotal(BigDecimal.TEN)));

        mockMvc.perform(post("/api/v1/order/table/discount")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Username", "test-user")
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data[0].id").value(1))
                .andExpect(jsonPath("$.data[0].discountTotal").value(10));
    }
}
