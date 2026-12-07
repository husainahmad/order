package com.harmoni.pos.order.http.controller;

import com.harmoni.pos.order.business.service.recommendation.RecommendationService;
import com.harmoni.pos.order.http.response.RestAPIResponse;
import com.harmoni.pos.order.model.dto.RecommendationRequestDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Display-only checkout suggestions. The POS client adds any accepted item via
 * the normal catalogue/order flow, so checkout still reprices and revalidates.
 */
@RestController
@RequestMapping("/api/v1/recommendations")
@RequiredArgsConstructor
public class RecommendationController {

    private final RecommendationService recommendationService;

    @PostMapping
    @PreAuthorize("hasAnyAuthority('order:view', 'menu:view', 'rbac:manage')")
    public ResponseEntity<RestAPIResponse> recommend(
            @RequestHeader("X-Username") String username,
            @Valid @RequestBody RecommendationRequestDto request) {
        return new ResponseEntity<>(RestAPIResponse.builder()
                .httpStatus(HttpStatus.OK.value())
                .data(recommendationService.recommend(request, username))
                .error(null)
                .build(), HttpStatus.OK);
    }
}
