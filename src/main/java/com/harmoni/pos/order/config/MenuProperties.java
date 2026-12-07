package com.harmoni.pos.order.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "menu.url")
public class MenuProperties {

    private String store;
    private String user;

    /**
     * Internal menu endpoint that expands the caller's brand/chain/store
     * assignments into the store ids they may report on.
     */
    private String scopeStores;

/**
     * Menu endpoint that prices a basket of sale lines against the promotion catalogue.
     */
    private String promotionPrice;

    /**
     * Internal menu endpoint that also accepts a validated customer voucher benefit.
     */
    private String promotionPriceInternal;

    /**
     * Menu endpoint that confirms a basket and names and prices every line in it.
     * <p>
     * This is the call that populates an order. It returns the product, category, SKU and
     * customization names and prices as the catalogue currently has them, so the order
     * service can store the sale as it was sold instead of looking each of them up again.
     */
    private String validateOrderItems;

    /**
     * Internal menu endpoint that reserves stock for a confirmed order.
     */
    private String inventoryReserve;

    /**
     * Internal menu endpoint that commits the reservations for a paid order.
     */
    private String inventoryCommit;

    /**
     * Internal menu endpoint that releases the reservations for a failed or voided order.
     */
    private String inventoryRelease;

    /**
     * Internal menu endpoint that resolves product details and stock for
     * recommendation candidates.
     */
    private String recommendationResolve;
}
