package com.harmoni.pos.order.business.service;

import com.harmoni.pos.order.model.DailyReport;
import com.harmoni.pos.order.model.OrderVolumeReport;
import com.harmoni.pos.order.model.ProductSalesReport;
import com.harmoni.pos.order.model.SettlementReport;
import com.harmoni.pos.order.model.TopProductReport;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Business service interface for generating various reports related to orders and products.
 */
public interface ReportBusinessService {

    /**
     * Generates a settlement report for a list of stores within a specified time period.
     *
     * @param storeIds  the IDs of the stores to include in the report
     * @param start     the start datetime of the reporting window
     * @param end       the end datetime of the reporting window
     * @param orderType the order-type code to scope to, or {@code null} for all channels
     * @return a {@link SettlementReport} containing aggregated sales and payment information
     */
    SettlementReport generateSettlementReport(List<Integer> storeIds, LocalDateTime start, LocalDateTime end,
                                              String orderType);

    /**
     * Retrieves the top-selling products for a list of stores within a specified time period.
     *
     * @param storeIds  the IDs of the stores to include in the report
     * @param start     the start datetime of the reporting window
     * @param end       the end datetime of the reporting window
     * @param limit     the maximum number of top products to return
     * @param orderType the order-type code to scope to, or {@code null} for all channels
     * @return a list of {@link TopProductReport} containing product sales data
     */
    List<TopProductReport> getTopProducts(List<Integer> storeIds, LocalDateTime start, LocalDateTime end, int limit,
                                          String orderType);

    /**
     * Retrieves the daily report for a list of stores within a specified time period.
     *
     * @param storeIds  the IDs of the stores to include in the report
     * @param start     the start datetime of the reporting window
     * @param end       the end datetime of the reporting window
     * @param orderType the order-type code to scope to, or {@code null} for all channels
     * @return a list of {@link DailyReport} containing daily sales and order data
     */
    List<DailyReport> getDailyReport(List<Integer> storeIds, LocalDateTime start, LocalDateTime end,
                                     String orderType);

    /**
     * Retrieves the product sales report for a list of stores within a specified time period.
     *
     * @param storeIds  the IDs of the stores to include in the report
     * @param start     the start datetime of the reporting window
     * @param end       the end datetime of the reporting window
     * @param orderType the order-type code to scope to, or {@code null} for all channels
     * @return a list of {@link ProductSalesReport} containing product sales data
     */
    List<ProductSalesReport> getSalesReport(List<Integer> storeIds, LocalDateTime start, LocalDateTime end,
                                            String orderType);

    /**
     * Retrieves the order volume report for a list of stores within a specified time period.
     *
     * @param storeIds  the IDs of the stores to include in the report
     * @param start     the start datetime of the reporting window
     * @param end       the end datetime of the reporting window
     * @param orderType the order-type code to scope to, or {@code null} for all channels
     * @return an {@link OrderVolumeReport} containing order volume data
     */
    OrderVolumeReport getOrderVolumeReport(List<Integer> storeIds, LocalDateTime start, LocalDateTime end,
                                           String orderType);
}
