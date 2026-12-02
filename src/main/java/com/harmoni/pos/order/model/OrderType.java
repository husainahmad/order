package com.harmoni.pos.order.model;

import java.util.Locale;

/**
 * The order channels a sale can belong to, keyed by the string codes the
 * dashboard and POS clients use ({@code DINE_IN}, {@code TAKEAWAY},
 * {@code DELIVERY}).
 *
 * <p>The channel is persisted on {@code orders.store_service_types_id}, not as
 * a code. The ids below mirror the constants the POS clients send when
 * confirming an order (dine-in 1, takeaway 3); delivery is the next store
 * service type. Keeping the translation here means the REST contract stays in
 * readable codes while the order queries keep filtering on the stored id.</p>
 */
public enum OrderType {
    DINE_IN(1),
    TAKEAWAY(3),
    DELIVERY(4);

    private final int storeServiceTypesId;

    OrderType(int storeServiceTypesId) {
        this.storeServiceTypesId = storeServiceTypesId;
    }

    /**
     * Resolves an order-type code to the store service type id stored on an order.
     *
     * @param code the order-type code, case insensitive; {@code null}/blank means all
     * @return the matching store service type id, or {@code null} when the caller
     *         asked for all channels or supplied an unknown code
     */
    public static Integer storeServiceTypesIdOf(String code) {
        if (code == null || code.isBlank()) {
            return null;
        }
        try {
            return valueOf(code.trim().toUpperCase(Locale.ROOT)).storeServiceTypesId;
        } catch (IllegalArgumentException unknown) {
            return null;
        }
    }
}
