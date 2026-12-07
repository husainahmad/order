package com.harmoni.pos.order.mapper;

import com.harmoni.pos.order.model.dto.BestSellerProductDto;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Sales-derived best-seller ranking.
 */
@Mapper
public interface BestSellerMapper {

    List<BestSellerProductDto> selectBestSellers(@Param("storeId") Integer storeId,
                                                 @Param("start") LocalDateTime start,
                                                 @Param("end") LocalDateTime end,
                                                 @Param("limit") int limit);
}
