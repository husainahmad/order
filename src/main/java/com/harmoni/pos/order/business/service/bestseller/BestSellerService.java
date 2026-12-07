package com.harmoni.pos.order.business.service.bestseller;

import com.harmoni.pos.order.model.dto.BestSellerResponseDto;

/**
 * Sales-derived best sellers for the POS.
 */
public interface BestSellerService {

    /**
     * Returns the top products by units sold over the configured window.
     *
     * @param username the operator whose store is used
     * @param limit    maximum products to return
     * @return the ranking, or an empty ranking when unavailable
     */
    BestSellerResponseDto getBestSellers(String username, Integer limit);
}
