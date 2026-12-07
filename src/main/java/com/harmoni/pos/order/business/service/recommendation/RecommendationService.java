package com.harmoni.pos.order.business.service.recommendation;

import com.harmoni.pos.order.model.dto.RecommendationRequestDto;
import com.harmoni.pos.order.model.dto.RecommendationResponseDto;

/**
 * Deterministic basket recommendations for the POS checkout.
 */
public interface RecommendationService {

    /**
     * Suggests add-ons for the current cart.
     *
     * @param request  the cart and optional customer context
     * @param username the operator whose store and tier apply
     * @return display-only suggestions, never authoritative pricing
     */
    RecommendationResponseDto recommend(RecommendationRequestDto request, String username);
}
