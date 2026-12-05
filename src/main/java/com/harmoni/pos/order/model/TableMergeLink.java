package com.harmoni.pos.order.model;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.Date;

/**
 * Current link of a child table to a merge master table.
 */
@Data
@Accessors(chain = true)
public class TableMergeLink {
    private Long id;
    private Integer storeId;
    private String masterTableNumber;
    private String memberTableNumber;
    private String createdBy;
    private Date createdAt;
}
