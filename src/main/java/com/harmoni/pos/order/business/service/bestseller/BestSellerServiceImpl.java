package com.harmoni.pos.order.business.service.bestseller;

import com.harmoni.pos.order.business.service.menu.UserService;
import com.harmoni.pos.order.config.BestSellerProperties;
import com.harmoni.pos.order.mapper.BestSellerMapper;
import com.harmoni.pos.order.model.dto.BestSellerProductDto;
import com.harmoni.pos.order.model.dto.BestSellerResponseDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Ranks products by units sold over a rolling window and caches the result per
 * store. The POS only needs product ids, so each order line is aggregated here.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BestSellerServiceImpl implements BestSellerService {

    private static final int DEFAULT_LIMIT = 10;
    private static final int MAX_LIMIT = 20;
    private static final int CACHE_POOL = 20;

    private final BestSellerMapper bestSellerMapper;
    private final UserService userService;
    private final BestSellerProperties properties;

    private final Map<Integer, CacheEntry> cache = new ConcurrentHashMap<>();

    @Override
    public BestSellerResponseDto getBestSellers(String username, Integer limit) {
        int size = limit == null || limit <= 0
                ? DEFAULT_LIMIT : Math.min(limit, MAX_LIMIT);
        if (!properties.isEnabled()) {
            return empty();
        }

        Integer storeId = userService.getUserDetail(username).getStore().getId();
        CacheEntry cached = cache.get(storeId);
        if (cached != null && !cached.expired(properties.getCacheSeconds())) {
            return slice(cached.response, size);
        }

        LocalDateTime end = LocalDateTime.now();
        LocalDateTime start = end.minusDays(Math.max(1, properties.getWindowDays()));
        List<BestSellerProductDto> products =
                bestSellerMapper.selectBestSellers(storeId, start, end, CACHE_POOL);

        BestSellerResponseDto response = new BestSellerResponseDto();
        response.setWindow(properties.getWindowDays() + "D");
        response.setComputedAt(Instant.now());
        response.setProducts(new ArrayList<>(products));
        cache.put(storeId, new CacheEntry(response));
        log.debug("Best sellers for store {}: {} products", storeId, products.size());
        return slice(response, size);
    }

    private static BestSellerResponseDto slice(BestSellerResponseDto source, int limit) {
        BestSellerResponseDto copy = new BestSellerResponseDto();
        copy.setWindow(source.getWindow());
        copy.setComputedAt(source.getComputedAt());
        List<BestSellerProductDto> products = source.getProducts();
        copy.setProducts(products.subList(0, Math.min(limit, products.size())));
        return copy;
    }

    private BestSellerResponseDto empty() {
        BestSellerResponseDto response = new BestSellerResponseDto();
        response.setWindow(properties.getWindowDays() + "D");
        response.setComputedAt(Instant.now());
        return response;
    }

    private record CacheEntry(BestSellerResponseDto response, Instant storedAt) {
        CacheEntry(BestSellerResponseDto response) {
            this(response, Instant.now());
        }

        boolean expired(long seconds) {
            return storedAt.plus(Duration.ofSeconds(seconds)).isBefore(Instant.now());
        }
    }
}
