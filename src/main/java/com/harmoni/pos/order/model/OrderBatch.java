package com.harmoni.pos.order.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;
import lombok.experimental.Accessors;

import java.util.Date;

@Data
@Accessors(chain = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class OrderBatch {
    private Integer id;
    private Integer orderId;
    private Integer batchNumber;
    private String status;
    private String idempotencyKey;
    private Date createdAt;
    private String createdBy;
    private Date confirmedAt;
    private String confirmedBy;
}
