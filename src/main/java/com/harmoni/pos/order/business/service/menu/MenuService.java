package com.harmoni.pos.order.business.service.menu;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.harmoni.pos.order.business.service.rest.RestClientService;
import com.harmoni.pos.order.config.MenuProperties;
import com.harmoni.pos.order.exception.BusinessBadRequestException;
import com.harmoni.pos.order.http.response.RestAPIResponse;
import com.harmoni.pos.order.model.dto.InventoryReservationRequestDto;
import com.harmoni.pos.order.model.dto.ValidateOrderItemsRequestDto;
import com.harmoni.pos.order.model.dto.ValidateOrderItemsResponseDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.io.Serializable;

/**
 * Service class responsible for fetching menu-related data such as SKUs with prices and products with names.
 * <p>
 * It communicates with external services via {@link RestClientService} and deserializes
 * the responses into DTOs using Jackson's {@link ObjectMapper}.
 * </p>
 */
@RequiredArgsConstructor
@Service("menuService")
public class MenuService implements Serializable {

    private final RestClientService restClientService;
    private final MenuProperties menuProperties;

    private final ObjectMapper objectMapper = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
            .configure(JsonParser.Feature.ALLOW_UNQUOTED_FIELD_NAMES, true);

    /**
     * Asks the menu service to confirm a whole basket and to name and price every line in it.
     * <p>
     * The menu service owns the catalogue. It knows which products a store sells, which SKU
     * prices apply at that store's tier, and what a customization choice costs, so it both
     * checks the basket and resolves the names and prices. This service passes on the IDs,
     * the quantities and the chosen options, and stores what comes back.
     * <p>
     * One call for the basket rather than one per line. Priced a line at a time, an order of
     * six items with options on each needs seven round trips and seven separate readings of
     * the catalogue, and a basket can straddle a rename or a re-tier between them.
     *
     * @param request  the store and the lines being ordered
     * @param username the operator the call is made on behalf of
     * @return the confirmed lines, carrying the catalogue's names and prices
     * @throws BusinessBadRequestException if the menu service could not be reached or
     *         answered with nothing, since a basket that was never checked cannot be sold
     */
    public ValidateOrderItemsResponseDto validateOrderItems(ValidateOrderItemsRequestDto request,
                                                            String username) {
        RestAPIResponse restAPIResponse = restClientService
                .post(username, menuProperties.getValidateOrderItems(), Mono.just(request),
                        ValidateOrderItemsRequestDto.class)
                .block();

        if (restAPIResponse == null || restAPIResponse.getData() == null) {
            // Deliberately not an empty answer. Silence here has to be distinguishable from
            // a genuinely empty basket: dropping a line that was never checked would sell
            // something the catalogue may no longer stock, at no price, with nothing in the
            // order to say why.
            throw new BusinessBadRequestException("exception.validateOrderItems.unavailable", null);
        }

        return objectMapper.convertValue(restAPIResponse.getData(),
                ValidateOrderItemsResponseDto.class);
    }

    /**
     * Reserves stock for a confirmed order or one appended batch.
     *
     * @param request  the order, store and flattened SKU/option quantities
     * @param username the operator the call is made on behalf of
     */
    public void reserve(InventoryReservationRequestDto request, String username) {
        RestAPIResponse response = restClientService
                .post(username, menuProperties.getInventoryReserve(), Mono.just(request),
                        InventoryReservationRequestDto.class)
                .block();
        if (response == null) {
            throw new BusinessBadRequestException("exception.inventory.reserve.unavailable", null);
        }
    }

    /**
     * Commits every reservation held for a paid order.
     *
     * @param orderNo  the order whose reservations should be committed
     * @param username the operator the call is made on behalf of
     */
    public void commitInventory(String orderNo, String username) {
        String url = String.format(menuProperties.getInventoryCommit(), encode(orderNo));
        RestAPIResponse response = restClientService
                .post(username, url, Mono.empty(), Object.class)
                .block();
        if (response == null) {
            throw new BusinessBadRequestException("exception.inventory.commit.unavailable", null);
        }
    }

    /**
     * Releases reservations for a failed or voided order.
     *
     * @param orderNo  the order whose reservations should be released
     * @param username the operator the call is made on behalf of
     */
    public void releaseInventory(String orderNo, String username) {
        releaseInventory(orderNo, null, username);
    }

    /**
     * Releases reservations for one appended batch, or every reservation for an
     * order when {@code batchNo} is {@code null}.
     *
     * @param orderNo  the order whose reservations should be released
     * @param batchNo  the appended batch to release, or {@code null} for all
     * @param username the operator the call is made on behalf of
     */
    public void releaseInventory(String orderNo, Integer batchNo, String username) {
        String url = String.format(menuProperties.getInventoryRelease(), encode(orderNo));
        if (batchNo != null) {
            url = url + "?batchNo=" + batchNo;
        }
        RestAPIResponse response = restClientService
                .post(username, url, Mono.empty(), Object.class)
                .block();
        if (response == null) {
            throw new BusinessBadRequestException("exception.inventory.release.unavailable", null);
        }
    }

    private static String encode(String value) {
        return java.net.URLEncoder.encode(value == null ? "" : value, java.nio.charset.StandardCharsets.UTF_8)
                .replace("+", "%20");
    }
}