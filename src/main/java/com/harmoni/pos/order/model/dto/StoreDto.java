package com.harmoni.pos.order.model.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class StoreDto {

    private Integer id;
    private String name;
    private String address;
    private String timeZone;

    /**
     * The chain the store belongs to. The menu service nests it in the store, and the
     * promotion engine needs its id and brand to match chain- and brand-scoped
     * promotions.
     */
    private Integer chainId;
    private ChainDto chain;
}