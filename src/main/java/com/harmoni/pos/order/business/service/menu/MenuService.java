package com.harmoni.pos.order.business.service.menu;

import com.harmoni.pos.order.business.service.rest.RestClientService;
import com.harmoni.pos.order.config.MenuProperties;
import com.harmoni.pos.order.exception.BusinessBadRequestException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.harmoni.pos.order.model.dto.InventoryReservationRequestDto;
import com.harmoni.pos.order.model.dto.RecommendationProductDto;
import com.harmoni.pos.order.model.dto.ResolveProductsRequestDto;
import com.harmoni.pos.order.model.dto.ValidateOrderItemsRequestDto;
import com.harmoni.pos.order.model.dto.ValidateOrderItemsResponseDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.io.Serializable;
import java.util.List;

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
        return restClientService
                .postData(username, menuProperties.getValidateOrderItems(), Mono.just(request),
                        ValidateOrderItemsRequestDto.class,
                        new TypeReference<ValidateOrderItemsResponseDto>() { })
                .blockOptional()
                .orElseThrow(() -> new BusinessBadRequestException(
                        "exception.validateOrderItems.unavailable", null));
    }

    /**
     * Reserves stock for a confirmed order or one appended batch.
     *
     * @param request  the order, store and flattened SKU/option quantities
     * @param username the operator the call is made on behalf of
     */
    public void reserve(InventoryReservationRequestDto request, String username) {
        restClientService.postVoid(username, menuProperties.getInventoryReserve(),
                Mono.just(request), InventoryReservationRequestDto.class).block();
    }

    /**
     * Commits every reservation held for a paid order.
     *
     * @param orderNo  the order whose reservations should be committed
     * @param username the operator the call is made on behalf of
     */
    public void commitInventory(String orderNo, String username) {
        String url = String.format(menuProperties.getInventoryCommit(), encode(orderNo));
        restClientService.postVoid(username, url, Mono.empty(), Object.class).block();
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
        restClientService.postVoid(username, url, Mono.empty(), Object.class).block();
    }

    /**
     * Resolves product names, images, orderable SKUs and tier prices for
     * recommendation candidates.
     *
     * @param storeId    the store whose tier and stock apply
     * @param productIds candidate product ids
     * @param username   the operator the call is made on behalf of
     * @return the resolved products, or an empty list when menu rejects or is down
     */
    public List<RecommendationProductDto> resolveRecommendationProducts(
            Integer storeId, List<Integer> productIds, String username) {
        ResolveProductsRequestDto request = new ResolveProductsRequestDto();
        request.setStoreId(storeId);
        request.setProductIds(productIds);
        return restClientService
                .postData(username, menuProperties.getRecommendationResolve(), Mono.just(request),
                        ResolveProductsRequestDto.class,
                        new TypeReference<List<RecommendationProductDto>>() { })
                .blockOptional()
                .orElseGet(List::of);
    }

    private static String encode(String value) {
        return java.net.URLEncoder.encode(value == null ? "" : value, java.nio.charset.StandardCharsets.UTF_8)
                .replace("+", "%20");
    }
}