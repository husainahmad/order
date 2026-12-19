package com.harmoni.pos.order.model.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * The components chosen from one combo group, for example the Side group of a
 * combo product.
 */
@Data
public class ComboGroupSelectionDto {

    @NotNull
    private Integer groupId;

    @Valid
    private List<ComboComponentSelectionDto> items = new ArrayList<>();
}
