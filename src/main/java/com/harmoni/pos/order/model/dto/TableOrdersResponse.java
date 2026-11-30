package com.harmoni.pos.order.model.dto;

import com.harmoni.pos.order.model.Order;
import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;
import java.util.List;

@Data
@Accessors(chain = true)
public class TableOrdersResponse {

    private List<Order> orders;
    private BigDecimal runningTotal;
}
