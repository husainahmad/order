package com.harmoni.pos.order.business.service;

import com.harmoni.pos.order.business.service.menu.UserService;
import com.harmoni.pos.order.mapper.ReportMapper;
import com.harmoni.pos.order.model.DailyReport;
import com.harmoni.pos.order.model.OrderType;
import com.harmoni.pos.order.model.OrderVolumeReport;
import com.harmoni.pos.order.model.PaymentSummary;
import com.harmoni.pos.order.model.ProductSalesReport;
import com.harmoni.pos.order.model.SettlementReport;
import com.harmoni.pos.order.model.TopProductReport;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Service implementation for generating sales and settlement reports.
 * Uses MyBatis mapper to fetch data from the database.
 */
@RequiredArgsConstructor
@Service("reportBusinessService")
public class ReportBusinessServiceImpl implements ReportBusinessService {

    private final ReportMapper reportMapper;
    private final UserService userService;

    /**
     * Generates a settlement report for the specified stores and time range.
     * The report includes total sales, order counts, and payment breakdowns.
     *
     * @param storeIds  the IDs of the stores to include in the report
     * @param start     the start datetime of the reporting window
     * @param end       the end datetime of the reporting window
     * @param orderType the order-type code to scope to, or {@code null} for all channels
     * @return a {@link SettlementReport} containing aggregated sales and payment information
     */

    @Override
    public SettlementReport generateSettlementReport(List<Integer> storeIds, LocalDateTime start, LocalDateTime end,
                                                     String orderType) {
        Integer storeServiceTypesId = OrderType.storeServiceTypesIdOf(orderType);

        // Fetch main report data
        SettlementReport report = reportMapper.getSettlementReport(storeIds, start, end, storeServiceTypesId);

        // Fetch payment breakdown
        List<PaymentSummary> paymentSummaries =
                reportMapper.getPaymentBreakdown(storeIds, start, end, storeServiceTypesId);

        // Convert list to Map for easy access in the report
        Map<String, BigDecimal> paymentBreakdown = new HashMap<>();
        for (PaymentSummary paymentSummary : paymentSummaries) {
            paymentBreakdown.put(paymentSummary.getPaymentType(), paymentSummary.getTotalAmount());
        }

        report.setPaymentBreakdown(paymentBreakdown);

        return report;
    }

    /**
     * Retrieves the top-selling products for the specified stores and time range.
     *
     * @param storeIds  the IDs of the stores to include in the report
     * @param start     the start datetime of the reporting window
     * @param end       the end datetime of the reporting window
     * @param limit     the maximum number of top products to return
     * @param orderType the order-type code to scope to, or {@code null} for all channels
     * @return a list of {@link TopProductReport} containing product sales data
     */
    @Override
    public List<TopProductReport> getTopProducts(List<Integer> storeIds, LocalDateTime start, LocalDateTime end, int limit,
                                                 String orderType) {
        return reportMapper.getTopProducts(storeIds, start, end, limit,
                OrderType.storeServiceTypesIdOf(orderType));
    }

    /**
     * Retrieves the daily report for the specified stores and time range.
     *
     * @param storeIds  the IDs of the stores to include in the report
     * @param start     the start datetime of the reporting window
     * @param end       the end datetime of the reporting window
     * @param orderType the order-type code to scope to, or {@code null} for all channels
     * @return a list of {@link DailyReport} containing daily sales and order data
     */
    @Override
    public List<DailyReport> getDailyReport(List<Integer> storeIds, LocalDateTime start, LocalDateTime end,
                                            String orderType) {
        return reportMapper.getDailyReport(storeIds, start, end,
                OrderType.storeServiceTypesIdOf(orderType));
    }

    /**
     * Retrieves the product sales report for the specified stores and time range.
     *
     * @param storeIds  the IDs of the stores to include in the report
     * @param start     the start datetime of the reporting window
     * @param end       the end datetime of the reporting window
     * @param orderType the order-type code to scope to, or {@code null} for all channels
     * @return a list of {@link ProductSalesReport} containing product sales data
     */
    @Override
    public List<ProductSalesReport> getSalesReport(List<Integer> storeIds, LocalDateTime start, LocalDateTime end,
                                                   String orderType) {
        return reportMapper.getSalesReport(storeIds, start, end,
                OrderType.storeServiceTypesIdOf(orderType));
    }

    /**
     * Retrieves the order volume report for the specified stores and time range.
     * The report includes total orders, peak time orders, and non-peak time orders.
     *
     * @param storeIds  the IDs of the stores to include in the report
     * @param start     the start datetime of the reporting window
     * @param end       the end datetime of the reporting window
     * @param orderType the order-type code to scope to, or {@code null} for all channels
     * @return an {@link OrderVolumeReport} containing order volume data
     */
    @Override
    public OrderVolumeReport getOrderVolumeReport(List<Integer> storeIds, LocalDateTime start, LocalDateTime end,
                                                  String orderType) {
        OrderVolumeReport report = reportMapper.getOrderVolumeReport(storeIds, start, end,
                OrderType.storeServiceTypesIdOf(orderType));
        if (report == null) {
            report = new OrderVolumeReport()
                    .setTotalOrders(0)
                    .setPeakTimeOrders(0)
                    .setNonPeakTimeOrders(0);
            return report;
        }

        int totalOrders = report.getTotalOrders() == null ? 0 : report.getTotalOrders();
        int peakTimeOrders = report.getPeakTimeOrders() == null ? 0 : report.getPeakTimeOrders();

        return report
                .setTotalOrders(totalOrders)
                .setPeakTimeOrders(peakTimeOrders)
                .setNonPeakTimeOrders(totalOrders - peakTimeOrders);
    }
}
