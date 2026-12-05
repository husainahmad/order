package com.harmoni.pos.order.model;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.Date;

/**
 * Audit record for a table merge, unmerge or final payment release.
 */
@Data
@Accessors(chain = true)
public class TableMergeEvent {
    public static final String ACTION_MERGE = "MERGE";
    public static final String ACTION_UNMERGE = "UNMERGE";
    public static final String ACTION_PAID = "PAID";

    private Long id;
    private Integer storeId;
    private String action;
    private String masterTableNumber;
    private String memberTableNumber;
    private String createdBy;
    private Date createdAt;
}
