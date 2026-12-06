package com.harmoni.pos.order.model.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * One SKU or customization option in an inventory reservation.
 */
@Data
public class InventoryReservationItemDto {

    private String itemType;
    private Integer itemId;
    private BigDecimal quantity;
}
