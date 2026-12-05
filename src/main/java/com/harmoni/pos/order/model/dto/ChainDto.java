package com.harmoni.pos.order.model.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * The chain a store belongs to, as returned nested inside the menu service's store.
 * <p>
 * Only the identifiers are modelled. The promotion engine matches chain and brand
 * scoped promotions against these ids, so the order service has to forward them with
 * every price request.
 *
 * @author husainahmad
 */
@Data
@Accessors(chain = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ChainDto {

    private Integer id;

    private Integer brandId;
}
