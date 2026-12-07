package com.harmoni.pos.order.model.dto;

import lombok.Data;

/**
 * One cart line sent to the recommendation engine.
 */
@Data
public class RecommendationItemDto {
    private Integer productId;
    private Integer categoryId;
    private Integer skuId;
    private Integer quantity;
}
