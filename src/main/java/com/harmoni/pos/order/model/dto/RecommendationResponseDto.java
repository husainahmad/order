package com.harmoni.pos.order.model.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * Upsell response for the cart panel.
 */
@Data
public class RecommendationResponseDto {
    private List<RecommendationSuggestionDto> suggestions = new ArrayList<>();
}
