package com.harmoni.pos.order.model.dto;

import lombok.Data;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Best-seller ranking for one store.
 */
@Data
public class BestSellerResponseDto {
    private String window;
    private Instant computedAt;
    private List<BestSellerProductDto> products = new ArrayList<>();
}
