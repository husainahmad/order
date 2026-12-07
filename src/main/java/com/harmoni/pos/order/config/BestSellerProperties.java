package com.harmoni.pos.order.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Best-seller ranking settings for the POS.
 */
@Data
@Component
@ConfigurationProperties(prefix = "harmoni.best-sellers")
public class BestSellerProperties {

    /** Whether the best-seller endpoint returns a ranking. */
    private boolean enabled = true;

    /** Rolling window used to aggregate PAID sales. */
    private int windowDays = 7;

    /** How long a store ranking is cached before it is recomputed. */
    private long cacheSeconds = 300;
}
