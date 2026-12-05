package com.harmoni.pos.order.business.service.customer;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.harmoni.pos.order.config.EventProperties;
import com.harmoni.pos.order.model.DiscountType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.util.UriComponentsBuilder;
import reactor.core.publisher.Mono;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * Client for the customer service's internal loyalty reward endpoints.
 * <p>
 * Checkout must not fail because loyalty is unavailable: an unreachable customer
 * service simply means no voucher is applied.
 */
@RequiredArgsConstructor
@Service
@Slf4j
public class CustomerLoyaltyService implements Serializable {

    private final EventProperties properties;

    private final ObjectMapper objectMapper = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    private WebClient client() {
        return WebClient.builder().baseUrl(properties.getCustomerBaseUrl()).build();
    }

    /**
     * Reserves the customer's best available voucher for this order.
     *
     * @param customerId the customer
     * @param orderKey   the order number
     * @return the reserved reward, or null when none is available
     */
    public ReservedReward reserveBest(long customerId, String orderKey, Integer brandId) {
        try {
            List<Map<String, Object>> rewards = client().get()
                    .uri(UriComponentsBuilder
                            .fromHttpUrl(properties.getCustomerBaseUrl() + "/internal/v1/loyalty/rewards")
                            .queryParam("customerId", customerId)
                            .queryParamIfPresent("brandId", java.util.Optional.ofNullable(brandId))
                            .toUriString())
                    .retrieve()
                    .bodyToMono(new org.springframework.core.ParameterizedTypeReference<List<Map<String, Object>>>() {
                    })
                    .block();
            if (rewards == null || rewards.isEmpty()) {
                return null;
            }
            Map<String, Object> chosen = rewards.get(0);
            String code = text(chosen.get("code"));
            if (code == null) {
                return null;
            }
            Map<String, Object> body = new java.util.HashMap<>();
            body.put("customerId", customerId);
            body.put("orderKey", orderKey);
            if (brandId != null) {
                body.put("brandId", brandId);
            }
            Map<String, Object> reserved = client().post()
                    .uri(properties.getCustomerBaseUrl() + "/internal/v1/loyalty/rewards/{code}/reserve", code)
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(body)
                    .retrieve()
                    .bodyToMono(new org.springframework.core.ParameterizedTypeReference<Map<String, Object>>() {
                    })
                    .block();
            return toReward(reserved == null ? chosen : reserved);
        } catch (Exception e) {
            log.warn("Loyalty reward unavailable for customer {}: {}", customerId, e.getMessage());
            return null;
        }
    }

    /**
     * Releases a reservation for an order that did not complete.
     *
     * @param code     the voucher code
     * @param orderKey the order number
     */
    public void release(String code, String orderKey) {
        if (code == null || orderKey == null) {
            return;
        }
        try {
            client().post()
                    .uri(properties.getCustomerBaseUrl() + "/internal/v1/loyalty/rewards/{code}/release", code)
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(Map.of("orderKey", orderKey))
                    .retrieve()
                    .bodyToMono(Void.class)
                    .block();
        } catch (Exception e) {
            log.warn("Could not release loyalty voucher {}: {}", code, e.getMessage());
        }
    }

    /**
     * Converts a row from the customer service into a reserved reward.
     *
     * @param row the row
     * @return the reserved reward, or null if the row is invalid
     */
    private ReservedReward toReward(Map<String, Object> row) {
        if (row == null) {
            return null;
        }
        String code = text(row.get("code"));
        String name = text(row.get("campaignName"));
        String type = text(row.get("discountType"));
        Object value = row.get("discountValue");
        if (code == null || type == null || value == null) {
            return null;
        }
        return new ReservedReward(code, name,
                DiscountType.valueOf(type),
                new BigDecimal(value.toString()));
    }

    private static String text(Object value) {
        return value == null ? null : value.toString();
    }

    /** A voucher the customer service has reserved for this order. */
    public record ReservedReward(String code, String name, DiscountType discountType, BigDecimal discountValue) {
    }
}
