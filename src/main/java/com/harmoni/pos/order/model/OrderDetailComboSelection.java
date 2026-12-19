package com.harmoni.pos.order.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;
import java.util.Date;

/**
 * One component of a combo product chosen on an order line, snapshotted at sale
 * time with the catalogue's names and extra charge so a historic receipt stays
 * readable after the combo definition changes.
 */
@Data
@Accessors(chain = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class OrderDetailComboSelection {

    private Long id;

    private Integer orderDetailId;

    private Integer orderDetailSkuId;

    private Integer groupId;

    private String groupName;

    private Integer componentProductId;

    private String componentProductName;

    private Integer componentSkuId;

    private String componentSkuName;

    /**
     * How many of this component one combo unit carries.
     */
    private Integer quantity;

    /**
     * Extra charge this component adds to one combo unit, before promotions.
     */
    private BigDecimal extraCharge;

    private Date createdAt;

    private Date updatedAt;

    private Date deletedAt;

    /**
     * The SKU line this selection belongs to while the order is being built.
     * Not persisted and not serialised: it only carries the generated line id
     * onto {@link #orderDetailSkuId} once the lines have been inserted.
     */
    @JsonIgnore
    private transient OrderDetailSku orderDetailSku;
}
