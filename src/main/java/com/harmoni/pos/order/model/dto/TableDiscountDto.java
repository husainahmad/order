package com.harmoni.pos.order.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

@Data
public class TableDiscountDto {

    @NotBlank
    private String tableNumber;

    @NotNull
    private Double discountTotal;

    private List<Integer> orderIds;
}
