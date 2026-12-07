package com.harmoni.pos.order.model.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * Menu response shape used by the recommendation engine.
 */
@Data
public class RecommendationProductDto {
    private Integer id;
    private String name;
    private Integer categoryId;
    private Boolean requiresCustomization;
    private ProductImageDto productImage;
    private List<Sku> skus;

    @Data
    public static class ProductImageDto {
        private String url;
    }

    @Data
    public static class Sku {
        private Integer id;
        private String name;
        private TierPrice tierPrice;
        private Boolean orderable;
        private BigDecimal availableQuantity;
    }

    @Data
    public static class TierPrice {
        private BigDecimal price;
    }
}
