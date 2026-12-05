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

    /** Master table of the merge group, or the queried table when not merged. */
    private String masterTableNumber;

    /** Child tables linked to the master; empty when the table is not merged. */
    private List<String> memberTableNumbers;
}
