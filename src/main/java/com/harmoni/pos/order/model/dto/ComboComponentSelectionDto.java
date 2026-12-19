package com.harmoni.pos.order.model.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * One component chosen inside a combo group, for example a Regular fries from
 * the Side group. Only identifiers and a count travel; names and extra charges
 * are resolved by the menu service from the catalogue.
 */
@Data
public class ComboComponentSelectionDto {

    @NotNull
    private Integer componentProductId;

    @NotNull
    private Integer componentSkuId;

    @NotNull
    @Min(1)
    private Integer quantity;
}
