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
import com.harmoni.pos.order.model.dto.StoreDto;
import com.harmoni.pos.order.model.dto.UserDto;
import com.harmoni.pos.order.model.recommendation.RecommendationCandidate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecommendationServiceImplTest {

    @Mock
    private RecommendationMapper recommendationMapper;

    @Mock
    private ReportBusinessService reportBusinessService;

    @Mock
    private MenuService menuService;

    @Mock
    private UserService userService;

    @InjectMocks
    private RecommendationServiceImpl service;

    @Test
    void coPurchaseWinsAndCartItemsAreExcluded() {
        when(userService.getUserDetail("cashier"))
                .thenReturn(new UserDto().setStore(new StoreDto().setId(7)));
        when(recommendationMapper.selectCoPurchased(anyInt(), anyList(), any(LocalDateTime.class), anyInt()))
                .thenReturn(List.of(candidate(20, 5), candidate(10, 9)));
        when(reportBusinessService.getTopProducts(anyList(), any(LocalDateTime.class),
                any(LocalDateTime.class), anyInt(), any()))
                .thenReturn(List.of(topProduct(20, 11)));
        when(menuService.resolveRecommendationProducts(7, List.of(20), "cashier"))
                .thenReturn(List.of(product(20, 3, false, true)));

        RecommendationResponseDto response = service.recommend(request(), "cashier");

        assertEquals(1, response.getSuggestions().size());
        assertEquals(20, response.getSuggestions().get(0).getProductId());
        assertEquals("FREQUENTLY_BOUGHT_WITH", response.getSuggestions().get(0).getReason());
        assertTrue(response.getSuggestions().get(0).getPrice().compareTo(new BigDecimal("25000")) == 0);
    }

    @Test
    void customerFavoriteIsUsedWhenNoCoPurchaseCandidateExists() {
        when(userService.getUserDetail("cashier"))
                .thenReturn(new UserDto().setStore(new StoreDto().setId(7)));
        when(recommendationMapper.selectCoPurchased(anyInt(), anyList(), any(LocalDateTime.class), anyInt()))
                .thenReturn(List.of());
        when(recommendationMapper.selectCustomerFavorites(anyInt(), anyInt(), any(LocalDateTime.class), anyInt()))
                .thenReturn(List.of(candidate(30, 4)));
        when(reportBusinessService.getTopProducts(anyList(), any(LocalDateTime.class),
                any(LocalDateTime.class), anyInt(), any()))
                .thenReturn(List.of());
        when(menuService.resolveRecommendationProducts(7, List.of(30), "cashier"))
                .thenReturn(List.of(product(30, 4, false, true)));

        RecommendationRequestDto request = request();
        request.setCustomerId(99);
        RecommendationResponseDto response = service.recommend(request, "cashier");

        assertEquals(1, response.getSuggestions().size());
        assertEquals("CUSTOMER_FAVORITE", response.getSuggestions().get(0).getReason());
    }

    @Test
    void unavailableOrCustomizationProductIsFiltered() {
        when(userService.getUserDetail("cashier"))
                .thenReturn(new UserDto().setStore(new StoreDto().setId(7)));
        when(recommendationMapper.selectCoPurchased(anyInt(), anyList(), any(LocalDateTime.class), anyInt()))
                .thenReturn(List.of(candidate(20, 5)));
        when(reportBusinessService.getTopProducts(anyList(), any(LocalDateTime.class),
                any(LocalDateTime.class), anyInt(), any()))
                .thenReturn(List.of());
        when(menuService.resolveRecommendationProducts(7, List.of(20), "cashier"))
                .thenReturn(List.of(product(20, 3, true, false)));

        RecommendationResponseDto response = service.recommend(request(), "cashier");

        assertTrue(response.getSuggestions().isEmpty());
    }

    private static RecommendationRequestDto request() {
        RecommendationItemDto item = new RecommendationItemDto();
        item.setProductId(10);
        item.setSkuId(11);
        item.setCategoryId(1);
        item.setQuantity(1);
        RecommendationRequestDto request = new RecommendationRequestDto();
        request.setItems(List.of(item));
        request.setLimit(3);
        return request;
    }

    private static RecommendationCandidate candidate(int productId, long occurrences) {
        RecommendationCandidate candidate = new RecommendationCandidate();
        candidate.setProductId(productId);
        candidate.setOccurrences(occurrences);
        return candidate;
    }

    private static TopProductReport topProduct(int productId, int quantity) {
        TopProductReport report = new TopProductReport();
        report.setProductId(productId);
        report.setQuantitySold(quantity);
        return report;
    }

    private static RecommendationProductDto product(int id, int categoryId,
                                                   boolean requiresCustomization,
                                                   boolean orderable) {
        RecommendationProductDto.Sku sku = new RecommendationProductDto.Sku();
        sku.setId(id * 10 + 1);
        sku.setName("SKU " + id);
        sku.setOrderable(orderable);
        RecommendationProductDto.TierPrice price = new RecommendationProductDto.TierPrice();
        price.setPrice(new BigDecimal("25000"));
        sku.setTierPrice(price);
        RecommendationProductDto product = new RecommendationProductDto();
        product.setId(id);
        product.setName("Product " + id);
        product.setCategoryId(categoryId);
        product.setRequiresCustomization(requiresCustomization);
        product.setSkus(List.of(sku));
        return product;
    }
}
