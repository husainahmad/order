package com.harmoni.pos.order.model.dto.pricing;

import com.harmoni.pos.order.model.DiscountType;
import lombok.Data;

import java.math.BigDecimal;

/** A customer voucher already validated and reserved with the customer service. */
@Data
public class VoucherBenefitDto {

    private String code;

    private String name;

    private DiscountType discountType;

    private BigDecimal discountValue;

    private String claimId;
}
