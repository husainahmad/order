package com.harmoni.pos.order.service;

import com.harmoni.pos.order.exception.BusinessNoContentRequestException;
import com.harmoni.pos.order.mapper.OrderMapper;
import com.harmoni.pos.order.mapper.OrderTransactionOutboxMapper;
import com.harmoni.pos.order.model.Order;
import com.harmoni.pos.order.model.OrderBatch;
import com.harmoni.pos.order.model.OrderDiscountUpdate;
import com.harmoni.pos.order.model.OrderDetail;
import com.harmoni.pos.order.model.OrderDetailComboSelection;
import com.harmoni.pos.order.model.OrderDetailSku;
import com.harmoni.pos.order.model.OrderDetailCustomization;
import com.harmoni.pos.order.model.OrderTransactionOutbox;
import com.harmoni.pos.order.model.OrderStatus;
import com.harmoni.pos.order.model.dto.TransactionEventPayload;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.ObjectUtils;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Implementation of {@link OrderService} that provides business logic
 * related to order creation, retrieval, updating, and deletion.
 *
 * <p>This service interacts with the {@link OrderMapper} for database operations
 * and {@link OrderDetailService} for handling order details.</p>
 *
 * @author Ahmad
 * @since 1.0
 */
@Slf4j
@RequiredArgsConstructor
@Service("orderService")
public class OrderServiceImpl implements OrderService {

    private final OrderMapper orderMapper;
    private final OrderDetailService orderDetailService;
    private final OrderDetailCustomizationService orderDetailCustomizationService;
    private final OrderDetailComboSelectionService orderDetailComboSelectionService;
    private final OrderTransactionOutboxMapper outboxMapper;
    private final OrderBatchService orderBatchService;

    /**
     * Generates a unique order number based on the store ID, current timestamp, and a random string.
     *
     * @param order the order for which to generate the order number
     * @return a unique order number string
     */
    @Override
    public String generateOrderNo(Order order) {
        String datePart = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        String randomPart = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        return "ORD" + order.getStore().getId() + "-" + datePart + "-" + randomPart;
    }

    /**
     * Deletes an order by its primary key.
     *
     * @param id the ID of the order to delete
     * @return number of rows affected
     */
    @Override
    public int deleteByPrimaryKey(Integer id) {
        return orderMapper.deleteByPrimaryKey(id);
    }

    /**
     * Inserts a new order and its details into the database.
     *
     * @param order the order to insert
     * @return number of rows affected
     */
    @Override
    @Transactional(transactionManager = "transactionSQLTransactionManager")
    public int insert(Order order) {
        order.setCreatedAt(new Date(System.currentTimeMillis()));
        int rowCount = orderMapper.insert(order);
        log.debug("{} Order Created ", rowCount);
        Date now = new Date(System.currentTimeMillis());
        OrderBatch batch = new OrderBatch()
                .setOrderId(order.getId())
                .setBatchNumber(1)
                .setStatus(OrderStatus.CONFIRMED.name())
                .setCreatedAt(now)
                .setCreatedBy(order.getCreatedBy())
                .setConfirmedAt(now)
                .setConfirmedBy(order.getCreatedBy());
        orderBatchService.insert(batch);
        for (OrderDetail orderDetail : order.getOrderDetails()) {
            orderDetail.setOrderId(order.getId());
            orderDetail.setOrderBatchId(batch.getId());
            orderDetail.setCreatedAt(now);
        }
        orderDetailService.insertBulk(order.getOrderDetails());
        return rowCount;
    }

    /**
     * Atomically checks for an existing order with the given idempotency key, and
     * inserts a new order only if no duplicate exists.
     *
     * <p>If {@code idempotencyKey} is non-blank and an order with that key already
     * exists in the database, the existing order is returned. Otherwise the key is
     * stored with the new order and both order + details are inserted in a single
     * transaction.</p>
     *
     * <p>Under concurrent requests with the same key, the database-level unique
     * constraint is the final guard. The losing transaction catches the
     * {@link DuplicateKeyException} and re-queries to return the winner's order.</p>
     *
     * @param order          the order to insert (with details already populated)
     * @param idempotencyKey the client-supplied key, may be {@code null}
     * @return the existing order (idempotency hit) or the newly inserted order
     */
    @Override
    @Transactional(transactionManager = "transactionSQLTransactionManager")
    public Order insertWithIdempotency(Order order, String idempotencyKey) {
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            Order existing = findByIdempotencyKey(idempotencyKey);
            if (existing != null) {
                return existing;
            }
            order.setIdempotencyKey(idempotencyKey);
        }

        try {
            insert(order);
        } catch (DuplicateKeyException e) {
            if (idempotencyKey != null && !idempotencyKey.isBlank()) {
                Order existing = findByIdempotencyKey(idempotencyKey);
                if (existing != null) {
                    return existing;
                }
            }
            throw e;
        }

        return order;
    }

    @Override
    public void recordPaidEvent(Order order, Date paidAt, Integer brandId) {
        outboxMapper.insert(new OrderTransactionOutbox()
                .setOrderId(order.getId())
                .setPayload(TransactionEventPayload.toJson(order, paidAt, brandId))
                .setCreatedAt(new Date(System.currentTimeMillis())));
    }

    /**
     * Retrieves an order by its primary key.
     *
     * @param id the ID of the order
     * @return the found {@link Order}
     * @throws BusinessNoContentRequestException if no order is found
     */
    @Override
    public Order selectByPrimaryKey(Integer id) {
        Order order = orderMapper.selectByPrimaryKey(id);
        if (order == null) {
            throw new BusinessNoContentRequestException(
                    BusinessNoContentRequestException.NO_CONTENT, null);
        }
        attachCustomizations(List.of(order));
        attachBatches(List.of(order));
        return order;
    }

    @Override
    public List<Order> selectByIds(List<Integer> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        List<Order> orders = orderMapper.selectByIds(ids);
        attachCustomizations(orders);
        attachBatches(orders);
        return orders;
    }

    @Override
    public Order selectByIdWithPayment(Integer id) {
        Order order = orderMapper.selectByIdWithPayment(id);
        if (order == null) {
            throw new BusinessNoContentRequestException(
                    BusinessNoContentRequestException.NO_CONTENT, null);
        }
        attachCustomizations(List.of(order));
        attachBatches(List.of(order));
        return order;
    }

    /**
     * Retrieves an order by its idempotency key.
     *
     * @param idempotencyKey the idempotency key sent by the client
     * @return the matching {@link Order}, or {@code null} if none exists
     */
    @Override
    public Order findByIdempotencyKey(String idempotencyKey) {
        Order order = orderMapper.selectByIdempotencyKey(idempotencyKey);
        if (order != null) {
            attachCustomizations(List.of(order));
            attachBatches(List.of(order));
        }
        return order;
    }

    /**
     * Retrieves a list of orders by store ID and date range.
     *
     * @param storeId the ID of the store
     * @param from the start timestamp (inclusive)
     * @param until the end timestamp (inclusive)
     * @return a list of matching {@link Order} objects
     */
    @Override
    public List<Order> selectByStoreId(Integer storeId, Timestamp from, Timestamp until) {
        List<Order> orders = orderMapper.selectByStoreId(storeId, from, until);
        attachCustomizations(orders);
        attachBatches(orders);
        return orders;
    }

    @Override
    public List<Integer> selectIdsByTableNumber(Integer storeId, String tableNumber,
                                                Timestamp from, Timestamp until) {
        if (storeId == null || tableNumber == null || tableNumber.isBlank()) {
            return List.of();
        }
        return orderMapper.selectIdsByTableNumber(storeId, tableNumber, from, until);
    }

    @Override
    public List<Integer> selectIdsByTableNumbers(Integer storeId, List<String> tableNumbers,
                                                 Timestamp from, Timestamp until) {
        if (storeId == null || tableNumbers == null || tableNumbers.isEmpty()) {
            return List.of();
        }
        return orderMapper.selectIdsByTableNumbers(storeId, tableNumbers, from, until);
    }

    /**
     * {@inheritDoc}
     * <p>
     * The choices are read in one batch for the whole page, exactly as the unpaged read
     * does, so paging adds no query per order.
     */
    @Override
    public List<Order> selectByStoreIdPaged(Integer storeId, Timestamp from, Timestamp until,
                                            Integer beforeId, int limit, Integer storeServiceTypesId) {
        List<Order> orders = orderMapper.selectByStoreIdPaged(
                storeId, from, until, beforeId, limit, storeServiceTypesId);
        attachCustomizations(orders);
        attachBatches(orders);
        return orders;
    }

    /**
     * Puts each line's customization choices back on the line they belong to.
     * <p>
     * The order queries join orders to details to lines but not to
     * {@code order_detail_sku_customizations}, because that join multiplies every row by the
     * number of choices on a line and the order mapper has no way to nest three levels of
     * collection. So the choices are fetched separately and grouped by line here. Doing it
     * here rather than in each caller is what stops the read paths drifting apart: an order
     * returned for a receipt and the same order returned by a list endpoint should describe
     * itself the same way, and a customised line that silently came back bare would print a
     * receipt that does not match the sale.
     * <p>
     * A line with no choices is left with the field unset rather than an empty list, matching
     * how a freshly built order behaves: the field is {@code NON_NULL}, so a plain line says
     * nothing about customizations rather than claiming it had none.
     *
     * @param orders the orders just read, each already carrying its lines
     */
    private void attachBatches(List<Order> orders) {
        if (ObjectUtils.isEmpty(orders)) {
            return;
        }
        List<Integer> orderIds = orders.stream()
                .filter(Objects::nonNull)
                .map(Order::getId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        if (orderIds.isEmpty()) {
            return;
        }
        List<OrderBatch> batches = orderBatchService.selectByOrderIds(orderIds);
        Map<Integer, List<OrderBatch>> byOrderId = ObjectUtils.isEmpty(batches)
                ? Map.of()
                : batches.stream()
                        .filter(Objects::nonNull)
                        .filter(batch -> batch.getOrderId() != null)
                        .collect(Collectors.groupingBy(OrderBatch::getOrderId));
        for (Order order : orders) {
            if (order == null || order.getId() == null) {
                continue;
            }
            order.setOrderBatches(byOrderId.getOrDefault(order.getId(), List.of()));
        }
    }

    /**
     * Puts each line's customization choices back on the line they belong to.
     * <p>
     * The order queries join orders to details to lines but not to
     * {@code order_detail_sku_customizations}, because that join multiplies every row by the
     * number of choices on a line and the order mapper has no way to nest three levels of
     * collection. So the choices are fetched separately and grouped by line here. Doing it
     * here rather than in each caller is what stops the read paths drifting apart: an order
     * returned for a receipt and the same order returned by a list endpoint should describe
     * itself the same way, and a customised line that silently came back bare would print a
     * receipt that does not match the sale.
     * <p>
     * A line with no choices is left with the field unset rather than an empty list, matching
     * how a freshly built order behaves: the field is {@code NON_NULL}, so a plain line says
     * nothing about customizations rather than claiming it had none.
     *
     * @param orders the orders just read, each already carrying its lines
     */
    private void attachCustomizations(List<Order> orders) {
        if (ObjectUtils.isEmpty(orders)) {
            return;
        }

        List<Integer> detailIds = orders.stream()
                .filter(Objects::nonNull)
                .map(Order::getOrderDetails)
                .filter(details -> !ObjectUtils.isEmpty(details))
                .flatMap(List::stream)
                .map(OrderDetail::getId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());

        if (detailIds.isEmpty()) {
            return;
        }

        List<OrderDetailCustomization> customizations =
                orderDetailCustomizationService.getByOrderDetailIds(detailIds);
        List<OrderDetailComboSelection> comboSelections =
                orderDetailComboSelectionService.getByOrderDetailIds(detailIds);
        if (ObjectUtils.isEmpty(customizations) && ObjectUtils.isEmpty(comboSelections)) {
            return;
        }

        Map<Integer, List<OrderDetailCustomization>> byDetail = ObjectUtils.isEmpty(customizations)
                ? Map.of()
                : customizations.stream()
                        .filter(c -> c.getOrderDetailId() != null)
                        .collect(Collectors.groupingBy(OrderDetailCustomization::getOrderDetailId));
        Map<Integer, List<OrderDetailComboSelection>> combosByDetail = ObjectUtils.isEmpty(comboSelections)
                ? Map.of()
                : comboSelections.stream()
                        .filter(c -> c.getOrderDetailId() != null)
                        .collect(Collectors.groupingBy(OrderDetailComboSelection::getOrderDetailId));

        for (Order order : orders) {
            if (order == null || ObjectUtils.isEmpty(order.getOrderDetails())) {
                continue;
            }
            for (OrderDetail orderDetail : order.getOrderDetails()) {
                List<OrderDetailCustomization> forDetail = byDetail.get(orderDetail.getId());
                if (!ObjectUtils.isEmpty(forDetail)) {
                    // Each choice names the SKU line it was made on, so hang it back on that
                    // line as well. Big (Hot) and Regular (Ice) are two groups on one product
                    // here, and a reader that only looked at the detail would have no way to
                    // tell which cup either belonged to.
                    attachToSkuLines(orderDetail, forDetail);
                    orderDetail.setCustomizations(forDetail);
                }
                List<OrderDetailComboSelection> combosForDetail = combosByDetail.get(orderDetail.getId());
                if (!ObjectUtils.isEmpty(combosForDetail)) {
                    attachCombosToSkuLines(orderDetail, combosForDetail);
                    orderDetail.setComboSelections(combosForDetail);
                }
            }
        }
    }

    /**
     * Reconnects each read combo selection to the SKU line it names, mirroring
     * {@link #attachToSkuLines}. The persisted {@code orderDetailSkuId} is the durable
     * link; the transient line object is set so callers can walk from a selection to
     * its variant without another lookup.
     */
    private static void attachCombosToSkuLines(OrderDetail orderDetail,
                                               List<OrderDetailComboSelection> selections) {
        if (ObjectUtils.isEmpty(orderDetail.getOrderDetailSkus())) {
            return;
        }
        Map<Integer, OrderDetailSku> skusById = orderDetail.getOrderDetailSkus().stream()
                .filter(sku -> sku != null && sku.getId() != null)
                .collect(Collectors.toMap(OrderDetailSku::getId, sku -> sku, (a, b) -> a));
        for (OrderDetailComboSelection selection : selections) {
            if (selection.getOrderDetailSkuId() != null) {
                selection.setOrderDetailSku(skusById.get(selection.getOrderDetailSkuId()));
            }
        }
    }

    /**
     * Reconnects each read customization group to the line it names.
     * <p>
     * The row keeps {@code orderDetailSkuId} as its durable link; this also points the
     * transient {@code orderDetailSku} at the actual line object, so a caller holding the
     * response can walk from a choice to its variant without a second lookup. Groups with
     * no line id were written before the column existed: they stay on the product line and
     * are left unlinked rather than guessed onto the first SKU.
     *
     * @param orderDetail the product line whose choices were just read
     * @param groups      the choices read for that line
     */
    private static void attachToSkuLines(OrderDetail orderDetail, List<OrderDetailCustomization> groups) {
        if (ObjectUtils.isEmpty(orderDetail.getOrderDetailSkus())) {
            return;
        }
        Map<Integer, OrderDetailSku> skusById = orderDetail.getOrderDetailSkus().stream()
                .filter(sku -> sku != null && sku.getId() != null)
                .collect(Collectors.toMap(OrderDetailSku::getId, sku -> sku, (a, b) -> a));
        for (OrderDetailCustomization group : groups) {
            if (group.getOrderDetailSkuId() != null) {
                group.setOrderDetailSku(skusById.get(group.getOrderDetailSkuId()));
            }
        }
    }

    /**
     * Updates an existing order.
     *
     * @param order the updated order object
     * @return number of rows affected
     */
    @Override
    public int updateByPrimaryKey(Order order) {
        return orderMapper.updateByPrimaryKey(order);
    }

    @Override
    public int updateStatusByIds(List<Integer> ids, String status, Date updatedAt) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        return orderMapper.updateStatusByIds(ids, status, updatedAt);
    }

    @Override
    public int applyDiscounts(List<OrderDiscountUpdate> entries, Date updatedAt) {
        if (entries == null || entries.isEmpty()) {
            return 0;
        }
        return orderMapper.applyDiscounts(entries, updatedAt);
    }

    /**
     * Voids (cancels) an order by marking its status as void.
     *
     * @param order the order to void
     * @return number of rows affected
     */
    @Override
    public int voidOrderById(Order order) {
        return orderMapper.voidById(order);
    }
}
