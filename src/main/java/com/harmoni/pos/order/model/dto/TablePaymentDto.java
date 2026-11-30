package com.harmoni.pos.order.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

@Data
public class TablePaymentDto {

    @NotBlank
    private String tableNumber;

    @NotNull
    private Integer paymentId;

    private List<Integer> orderIds;
}
