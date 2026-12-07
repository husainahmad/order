package com.harmoni.pos.order.business.service.recommendation;

import com.harmoni.pos.order.business.service.ReportBusinessService;
import com.harmoni.pos.order.business.service.menu.MenuService;
import com.harmoni.pos.order.business.service.menu.UserService;
import com.harmoni.pos.order.mapper.RecommendationMapper;
import com.harmoni.pos.order.model.TopProductReport;
import com.harmoni.pos.order.model.dto.RecommendationItemDto;
import com.harmoni.pos.order.model.dto.RecommendationProductDto;
import com.harmoni.pos.order.model.dto.RecommendationRequestDto;
import com.harmoni.pos.order.model.dto.RecommendationResponseDto;
import com.harmoni.pos.order.model.dto.RecommendationSuggestionDto;
import com.harmoni.pos.order.model.recommendation.RecommendationCandidate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Deterministic recommendation engine. It chooses candidates from order history
 * and popularity; the AI service only rewrites the short copy on the client.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RecommendationServiceImpl implements RecommendationService {

    private static final String FREQUENTLY_BOUGHT_WITH = "FREQUENTLY_BOUGHT_WITH";
    private static final String CUSTOMER_FAVORITE = "CUSTOMER_FAVORITE";
    private static final String POPULAR_TODAY = "POPULAR_TODAY";

    private static final int CANDIDATE_POOL = 12;
    private static final int DEFAULT_LIMIT = 3;
    private static final int MAX_LIMIT = 5;

    private final RecommendationMapper recommendationMapper;
    private final ReportBusinessService reportBusinessService;
    private final MenuService menuService;
    private final UserService userService;

    @Value("${harmoni.recommendations.enabled:true}")
    private boolean enabled = true;

    @Override
    public RecommendationResponseDto recommend(RecommendationRequestDto request, String username) {
        RecommendationResponseDto response = new RecommendationResponseDto();
        if (!enabled || request == null || request.getItems() == null
                || request.getItems().isEmpty()) {
            return response;
        }

        Integer storeId = userService.getUserDetail(username).getStore().getId();
        Set<Integer> cartProducts = new HashSet<>();
        for (RecommendationItemDto item : request.getItems()) {
            if (item != null && item.getProductId() != null) {
                cartProducts.add(item.getProductId());
            }
        }
        if (cartProducts.isEmpty()) {
            return response;
        }

        Map<Integer, Double> scores = new HashMap<>();
        Map<Integer, String> reasons = new HashMap<>();
        LocalDateTime now = LocalDateTime.now();
        addCoPurchases(storeId, cartProducts, now, scores, reasons);
        addCustomerFavorites(request.getCustomerId(), storeId, now, scores, reasons);
        addPopular(storeId, request.getOrderType(), now, scores, reasons);
        cartProducts.forEach(id -> {
            scores.remove(id);
            reasons.remove(id);
        });

        List<Integer> candidateIds = scores.entrySet().stream()
                .sorted(Map.Entry.<Integer, Double>comparingByValue().reversed())
                .map(Map.Entry::getKey)
                .limit(CANDIDATE_POOL)
                .toList();
        if (candidateIds.isEmpty()) {
            return response;
        }

        List<RecommendationProductDto> products = resolveProducts(storeId, candidateIds, username);
        int limit = request.getLimit() == null || request.getLimit() <= 0
                ? DEFAULT_LIMIT : Math.min(request.getLimit(), MAX_LIMIT);
        response.setSuggestions(pickSuggestions(products, scores, reasons, limit));
        return response;
    }

    private void addCoPurchases(Integer storeId, Set<Integer> cartProducts, LocalDateTime now,
                                Map<Integer, Double> scores, Map<Integer, String> reasons) {
        List<RecommendationCandidate> candidates = recommendationMapper.selectCoPurchased(
                storeId, new ArrayList<>(cartProducts), now.minusDays(90), 40);
        addNormalized(candidates, 0.55, FREQUENTLY_BOUGHT_WITH, scores, reasons);
    }

    private void addCustomerFavorites(Integer customerId, Integer storeId, LocalDateTime now,
                                      Map<Integer, Double> scores, Map<Integer, String> reasons) {
        if (customerId == null || customerId <= 0) {
            return;
        }
        List<RecommendationCandidate> candidates = recommendationMapper.selectCustomerFavorites(
                customerId, storeId, now.minusDays(180), 40);
        addNormalized(candidates, 0.30, CUSTOMER_FAVORITE, scores, reasons);
    }

    private void addPopular(Integer storeId, String orderType, LocalDateTime now,
                            Map<Integer, Double> scores, Map<Integer, String> reasons) {
        LocalDateTime start = now.toLocalDate().atStartOfDay();
        List<RecommendationCandidate> candidates = reportBusinessService
                .getTopProducts(new ArrayList<>(List.of(storeId)), start, now, 40, orderType)
                .stream()
                .filter(Objects::nonNull)
                .map(this::toCandidate)
                .toList();
        addNormalized(candidates, 0.15, POPULAR_TODAY, scores, reasons);
    }

    private void addNormalized(List<RecommendationCandidate> candidates, double weight,
                               String reason, Map<Integer, Double> scores,
                               Map<Integer, String> reasons) {
        long max = candidates.stream()
                .filter(candidate -> candidate != null && candidate.getProductId() != null)
                .mapToLong(RecommendationCandidate::getOccurrences)
                .max()
                .orElse(0);
        if (max <= 0) {
            return;
        }
        for (RecommendationCandidate candidate : candidates) {
            if (candidate == null || candidate.getProductId() == null) {
                continue;
            }
            double normalized = (double) candidate.getOccurrences() / max;
            scores.merge(candidate.getProductId(), weight * normalized, Double::sum);
            reasons.putIfAbsent(candidate.getProductId(), reason);
        }
    }

    private RecommendationCandidate toCandidate(TopProductReport report) {
        RecommendationCandidate candidate = new RecommendationCandidate();
        candidate.setProductId(report.getProductId());
        candidate.setOccurrences(report.getQuantitySold() == null ? 0 : report.getQuantitySold());
        return candidate;
    }

    private List<RecommendationProductDto> resolveProducts(Integer storeId, List<Integer> ids,
                                                           String username) {
        try {
            return menuService.resolveRecommendationProducts(storeId, ids, username);
        } catch (RuntimeException error) {
            log.warn("Could not resolve recommendation candidates for store {}: {}",
                    storeId, error.getMessage());
            return List.of();
        }
    }

    private List<RecommendationSuggestionDto> pickSuggestions(
            List<RecommendationProductDto> products, Map<Integer, Double> scores,
            Map<Integer, String> reasons, int limit) {
        List<RecommendationSuggestionDto> uniqueCategories = new ArrayList<>();
        List<RecommendationSuggestionDto> overflow = new ArrayList<>();
        Set<Integer> categories = new HashSet<>();

        for (RecommendationProductDto product : products) {
            RecommendationSuggestionDto suggestion = toSuggestion(product, scores, reasons);
            if (suggestion == null) {
                continue;
            }
            if (categories.add(product.getCategoryId())) {
                uniqueCategories.add(suggestion);
            } else {
                overflow.add(suggestion);
            }
            if (uniqueCategories.size() == limit) {
                return uniqueCategories;
            }
        }
        for (RecommendationSuggestionDto suggestion : overflow) {
            if (uniqueCategories.size() == limit) {
                break;
            }
            uniqueCategories.add(suggestion);
        }
        return uniqueCategories;
    }

    private RecommendationSuggestionDto toSuggestion(RecommendationProductDto product,
                                                     Map<Integer, Double> scores,
                                                     Map<Integer, String> reasons) {
        if (product == null || product.getId() == null
                || Boolean.TRUE.equals(product.getRequiresCustomization())
                || product.getSkus() == null) {
            return null;
        }
        RecommendationProductDto.Sku sku = product.getSkus().stream()
                .filter(Objects::nonNull)
                .filter(item -> Boolean.TRUE.equals(item.getOrderable()))
                .findFirst()
                .orElse(null);
        if (sku == null || sku.getId() == null || sku.getTierPrice() == null
                || sku.getTierPrice().getPrice() == null) {
            return null;
        }

        RecommendationSuggestionDto suggestion = new RecommendationSuggestionDto();
        suggestion.setProductId(product.getId());
        suggestion.setSkuId(sku.getId());
        suggestion.setCategoryId(product.getCategoryId());
        suggestion.setName(product.getName());
        suggestion.setSkuName(sku.getName());
        suggestion.setImageUrl(product.getProductImage() == null
                ? null : product.getProductImage().getUrl());
        suggestion.setPrice(sku.getTierPrice().getPrice());
        suggestion.setReason(reasons.getOrDefault(product.getId(), POPULAR_TODAY));
        suggestion.setScore(scores.getOrDefault(product.getId(), 0.0));
        suggestion.setRequiresCustomization(false);
        return suggestion;
    }
}
