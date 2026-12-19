package com.harmoni.pos.order.model.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * One combo component the menu service confirmed, named and surcharged from
 * the catalogue at the store's tier.
 */
@Data
public class ValidatedComboSelectionDto {

    private Integer groupId;

    private String groupName;

    private Integer componentProductId;

    private String componentProductName;

    private Integer componentSkuId;

    private String componentSkuName;

    /**
     * How many of this component one combo unit carries.
     */
    private Integer quantity;

    /**
     * The extra charge this component adds to one combo unit, before any
     * promotion. Zero when the component is part of the base combo price.
     */
    private BigDecimal extraCharge;
}
