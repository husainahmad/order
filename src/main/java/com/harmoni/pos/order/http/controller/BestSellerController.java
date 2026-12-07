package com.harmoni.pos.order.http.controller;

import com.harmoni.pos.order.business.service.bestseller.BestSellerService;
import com.harmoni.pos.order.http.response.RestAPIResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Sales-derived best sellers for POS badges.
 */
@RestController
@RequestMapping("/api/v1/best-sellers")
@RequiredArgsConstructor
public class BestSellerController {

    private final BestSellerService bestSellerService;

    @GetMapping
    @PreAuthorize("hasAnyAuthority('order:view', 'menu:view', 'rbac:manage')")
    public ResponseEntity<RestAPIResponse> getBestSellers(
            @RequestHeader("X-Username") String username,
            @RequestParam(value = "limit", required = false) Integer limit) {
        return new ResponseEntity<>(RestAPIResponse.builder()
                .httpStatus(HttpStatus.OK.value())
                .data(bestSellerService.getBestSellers(username, limit))
                .error(null)
                .build(), HttpStatus.OK);
    }
}
