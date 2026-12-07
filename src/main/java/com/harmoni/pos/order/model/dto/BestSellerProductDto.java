package com.harmoni.pos.order.model.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * One product in the best-seller ranking. Display details are resolved by the
 * POS from its catalogue; this is only the ranking identity and counts.
 */
@Data
public class BestSellerProductDto {
    private Integer productId;
    private long units;
    private BigDecimal revenue;
}
