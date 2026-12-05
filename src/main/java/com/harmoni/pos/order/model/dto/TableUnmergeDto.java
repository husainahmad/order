package com.harmoni.pos.order.model.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * Request body for unmerging a table from its master (or dissolving the group
 * when the master itself is given).
 */
@Data
public class TableUnmergeDto {

    @NotBlank
    private String tableNumber;
}
