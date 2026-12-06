package com.harmoni.pos.order.model.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * Reserves stock for an order or an appended batch.
 */
@Data
public class InventoryReservationRequestDto {

    private String orderNo;
    private Integer batchNo = 0;
    private Integer storeId;
    private List<InventoryReservationItemDto> items = new ArrayList<>();
}
