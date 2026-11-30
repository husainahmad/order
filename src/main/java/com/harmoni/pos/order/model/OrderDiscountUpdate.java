package com.harmoni.pos.order.model;

import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;

@Data
@Accessors(chain = true)
public class OrderDiscountUpdate {
    private Integer id;
    private BigDecimal discountTotal;
    private BigDecimal grandTotal;
}
