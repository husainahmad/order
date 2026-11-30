package com.harmoni.pos.order.http.controller;

import com.harmoni.pos.order.business.service.OrderPaymentBusinessService;
import com.harmoni.pos.order.business.service.TableBillBusinessService;
import com.harmoni.pos.order.http.response.RestAPIResponse;
import com.harmoni.pos.order.model.dto.OrderPaymentDto;
import com.harmoni.pos.order.model.dto.TableDiscountDto;
import com.harmoni.pos.order.model.dto.TablePaymentDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * REST controller for handling order payment-related operations in the POS system.
 * <p>
 * Exposes endpoints for clients to process order payments.
 * </p>
 */
@RequiredArgsConstructor
@RestController
@Slf4j
@RequestMapping("/api/v1/order")
public class OrderPaymentController {

    private final OrderPaymentBusinessService orderPaymentBusinessService;
    private final TableBillBusinessService tableBillBusinessService;

    /**
     * Processes payment for an order.
     * <p>
     * Expects a valid {@link OrderPaymentDto} payload and an X-Username header identifying the user.
     * </p>
     *
     * @param orderPaymentDto the payment details for the order
     * @param username        the username extracted from the X-Username header
     * @return a {@link ResponseEntity} containing a {@link RestAPIResponse} with the result of the payment processing
     */
    @PutMapping("")
    @PreAuthorize("hasAnyAuthority('order:view', 'terminal:view', 'availability:view', 'rbac:manage')")
    public ResponseEntity<RestAPIResponse> payOrder(@Valid @RequestBody OrderPaymentDto orderPaymentDto,
                                                     @RequestHeader("X-Username") String username) {
        RestAPIResponse restAPIResponse = RestAPIResponse.builder()
                .data(orderPaymentBusinessService.processPayment(orderPaymentDto, username))
                .build();
        return new ResponseEntity<>(restAPIResponse, HttpStatus.CREATED);
    }

    @PutMapping("/table/pay")
    @PreAuthorize("hasAnyAuthority('order:view', 'terminal:view', 'availability:view', 'rbac:manage')")
    public ResponseEntity<RestAPIResponse> payTableOrders(@Valid @RequestBody TablePaymentDto paymentDto,
                                                           @RequestHeader("X-Username") String username) {
        RestAPIResponse restAPIResponse = RestAPIResponse.builder()
                .data(tableBillBusinessService.payOrders(paymentDto, username))
                .build();
        return new ResponseEntity<>(restAPIResponse, HttpStatus.CREATED);
    }

    @PostMapping("/table/discount")
    @PreAuthorize("hasAnyAuthority('order:view', 'terminal:view', 'availability:view', 'rbac:manage')")
    public ResponseEntity<RestAPIResponse> applyTableDiscount(@Valid @RequestBody TableDiscountDto discountDto,
                                                              @RequestHeader("X-Username") String username) {
        RestAPIResponse restAPIResponse = RestAPIResponse.builder()
                .data(tableBillBusinessService.applyDiscount(discountDto, username))
                .build();
        return new ResponseEntity<>(restAPIResponse, HttpStatus.CREATED);
    }

}
