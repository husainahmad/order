package com.harmoni.pos.order.mapper;

import com.harmoni.pos.order.model.DailyReport;
import com.harmoni.pos.order.model.OrderVolumeReport;
import com.harmoni.pos.order.model.PaymentSummary;
import com.harmoni.pos.order.model.ProductSalesReport;
import com.harmoni.pos.order.model.SettlementReport;
import com.harmoni.pos.order.model.TopProductReport;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface ReportMapper {

    SettlementReport getSettlementReport(@Param("storeIds") List<Integer> storeIds,
                                         @Param("start") LocalDateTime start,
                                         @Param("end") LocalDateTime end,
                                         @Param("storeServiceTypesId") Integer storeServiceTypesId);

    List<PaymentSummary> getPaymentBreakdown(@Param("storeIds") List<Integer> storeIds,
                                             @Param("start") LocalDateTime start,
                                             @Param("end") LocalDateTime end,
                                             @Param("storeServiceTypesId") Integer storeServiceTypesId);

    List<TopProductReport> getTopProducts(@Param("storeIds") List<Integer> storeIds,
                                          @Param("start") LocalDateTime start,
                                          @Param("end") LocalDateTime end,
                                          @Param("limit") int limit,
                                          @Param("storeServiceTypesId") Integer storeServiceTypesId);

    List<DailyReport> getDailyReport(@Param("storeIds") List<Integer> storeIds,
                                     @Param("start") LocalDateTime start,
                                     @Param("end") LocalDateTime end,
                                     @Param("storeServiceTypesId") Integer storeServiceTypesId);

    List<ProductSalesReport> getSalesReport(@Param("storeIds") List<Integer> storeIds,
                                            @Param("start") LocalDateTime start,
                                            @Param("end") LocalDateTime end,
                                            @Param("storeServiceTypesId") Integer storeServiceTypesId);

    OrderVolumeReport getOrderVolumeReport(@Param("storeIds") List<Integer> storeIds,
                                           @Param("start") LocalDateTime start,
                                           @Param("end") LocalDateTime end,
                                           @Param("storeServiceTypesId") Integer storeServiceTypesId);

}
