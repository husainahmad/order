package com.harmoni.pos.order.business.service.bestseller;

import com.harmoni.pos.order.business.service.menu.UserService;
import com.harmoni.pos.order.config.BestSellerProperties;
import com.harmoni.pos.order.mapper.BestSellerMapper;
import com.harmoni.pos.order.model.dto.BestSellerProductDto;
import com.harmoni.pos.order.model.dto.BestSellerResponseDto;
import com.harmoni.pos.order.model.dto.StoreDto;
import com.harmoni.pos.order.model.dto.UserDto;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BestSellerServiceImplTest {

    @Mock
    private BestSellerMapper bestSellerMapper;

    @Mock
    private UserService userService;

    @Mock
    private BestSellerProperties properties;

    @InjectMocks
    private BestSellerServiceImpl service;

    private void enableProperties() {
        lenient().when(properties.isEnabled()).thenReturn(true);
        lenient().when(properties.getWindowDays()).thenReturn(7);
        lenient().when(properties.getCacheSeconds()).thenReturn(300L);
    }

    @Test
    void ranksByUnitsAndCapsTheRequestedLimit() {
        enableProperties();
        when(userService.getUserDetail("cashier"))
                .thenReturn(new UserDto().setStore(new StoreDto().setId(7)));
        when(bestSellerMapper.selectBestSellers(eq(7), any(LocalDateTime.class),
                any(LocalDateTime.class), anyInt()))
                .thenReturn(List.of(product(56, 42, "756000"), product(57, 30, "540000")));

        BestSellerResponseDto response = service.getBestSellers("cashier", 1);

        assertEquals("7D", response.getWindow());
        assertEquals(1, response.getProducts().size());
        assertEquals(56, response.getProducts().get(0).getProductId());
        assertEquals(42, response.getProducts().get(0).getUnits());
    }

    @Test
    void secondCallUsesTheStoreCache() {
        enableProperties();
        when(userService.getUserDetail("cashier"))
                .thenReturn(new UserDto().setStore(new StoreDto().setId(7)));
        when(bestSellerMapper.selectBestSellers(eq(7), any(LocalDateTime.class),
                any(LocalDateTime.class), anyInt()))
                .thenReturn(List.of(product(56, 42, "756000")));

        service.getBestSellers("cashier", 10);
        service.getBestSellers("cashier", 10);

        verify(bestSellerMapper, times(1)).selectBestSellers(eq(7), any(LocalDateTime.class),
                any(LocalDateTime.class), anyInt());
    }

    private static BestSellerProductDto product(int id, long units, String revenue) {
        BestSellerProductDto product = new BestSellerProductDto();
        product.setProductId(id);
        product.setUnits(units);
        product.setRevenue(new BigDecimal(revenue));
        return product;
    }
}
