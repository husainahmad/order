package com.harmoni.pos.order.mapper;

import com.harmoni.pos.order.model.recommendation.RecommendationCandidate;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Basket co-purchase and customer-favourite queries for recommendations.
 */
@Mapper
public interface RecommendationMapper {

    List<RecommendationCandidate> selectCoPurchased(@Param("storeId") Integer storeId,
                                                    @Param("productIds") List<Integer> productIds,
                                                    @Param("since") LocalDateTime since,
                                                    @Param("limit") int limit);

    List<RecommendationCandidate> selectCustomerFavorites(@Param("customerId") Integer customerId,
                                                          @Param("storeId") Integer storeId,
                                                          @Param("since") LocalDateTime since,
                                                          @Param("limit") int limit);
}
