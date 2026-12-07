package com.harmoni.pos.order.model.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * Internal menu request to resolve product details for recommendation candidates.
 */
@Data
public class ResolveProductsRequestDto {
    private Integer storeId;
    private List<Integer> productIds = new ArrayList<>();
}
