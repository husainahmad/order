package com.harmoni.pos.order.model.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * One display-only upsell suggestion. Price comes from the catalogue and is
 * never authoritative for checkout.
 */
@Data
public class RecommendationSuggestionDto {
    private Integer productId;
    private Integer skuId;
    private Integer categoryId;
    private String name;
    private String skuName;
    private String imageUrl;
    private BigDecimal price;
    private String reason;
    private double score;
    private boolean requiresCustomization;
}
