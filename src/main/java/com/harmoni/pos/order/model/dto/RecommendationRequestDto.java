package com.harmoni.pos.order.model.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * Checkout upsell request. The store is resolved from the caller, not trusted
 * from the client.
 */
@Data
public class RecommendationRequestDto {
    private Integer customerId;
    private String orderType;
    private String language;
    private Integer limit;
    @NotEmpty
    @Valid
    private List<RecommendationItemDto> items = new ArrayList<>();
}
