package com.harmoni.pos.order.model.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.List;

@Data
public class OrderItemsRequestDto {

    private Integer orderId;

    @JsonProperty("orderDetails")
    private List<OrderDetailDto> orderDetailDtos;
}
