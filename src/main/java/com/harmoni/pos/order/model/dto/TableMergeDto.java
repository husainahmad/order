package com.harmoni.pos.order.model.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * Request body for merging one table's open bill into a master table.
 */
@Data
public class TableMergeDto {

    @NotBlank
    private String sourceTableNumber;

    @NotBlank
    private String targetTableNumber;
}
