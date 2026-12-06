package com.harmoni.pos.order.business.service;

import com.harmoni.pos.order.business.service.customer.CustomerLoyaltyService;
import com.harmoni.pos.order.business.service.menu.MenuService;
import com.harmoni.pos.order.business.service.menu.UserService;
import com.harmoni.pos.order.business.service.promotion.OrderPromotionService;
import com.harmoni.pos.order.component.CallerScope;
import com.harmoni.pos.order.component.CallerScopeContext;
import com.harmoni.pos.order.exception.BusinessBadRequestException;
import com.harmoni.pos.order.exception.ScopeAccessDeniedException;
import com.harmoni.pos.order.model.CalculatedOrder;
import com.harmoni.pos.order.model.OrderBatch;
import com.harmoni.pos.order.model.OrderCustomer;
import com.harmoni.pos.order.model.OrderDetail;
import com.harmoni.pos.order.model.OrderDetailSku;
import com.harmoni.pos.order.model.OrderItemDiscount;
import com.harmoni.pos.order.model.Order;
import com.harmoni.pos.order.model.OrderPage;
import com.harmoni.pos.order.model.OrderStatus;
import com.harmoni.pos.order.model.OrderType;
import com.harmoni.pos.order.model.TableMergeGroup;
import com.harmoni.pos.order.model.dto.OrderDto;
import com.harmoni.pos.order.model.dto.OrderItemsRequestDto;
import com.harmoni.pos.order.model.dto.TableOrdersResponse;
import com.harmoni.pos.order.model.dto.UserDto;
import com.harmoni.pos.order.model.dto.pricing.OrderItemDiscountSnapshotDto;
import com.harmoni.pos.order.service.OrderBatchService;
import com.harmoni.pos.order.service.OrderCustomerService;
import com.harmoni.pos.order.service.OrderDetailService;
import com.harmoni.pos.order.service.OrderItemDiscountService;
import com.harmoni.pos.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.ObjectUtils;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.ZoneId;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.harmoni.pos.order.utils.DateTimeUtils.getDailyTimeRange;

/**
 * Implementation of {@link OrderBusinessService} that handles business logic
 * related to processing orders including calculations, confirmation, and retrieval.
 */
@RequiredArgsConstructor
@Service("orderBusinessService")
@Slf4j
public class OrderBusinessServiceImpl implements OrderBusinessService {

    /**
     * The customer ID recorded for a sale made to nobody in particular. The orders table
     * already used this value, so it is kept rather than replaced with null.
     */
    private static final int WALK_IN_CUSTOMER_ID = -1;

    /**
     * How many orders a page holds when the caller does not say. Large enough that a busy
     * lunch service scrolls a couple of screens before asking again, small enough that the
     * response stays quick to render.
     */
    private static final int DEFAULT_PAGE_SIZE = 50;

    /**
     * The most orders one page may hold. A client asking for more is given this instead:
     * the endpoint joins every line and choice of every order it returns, so an unbounded
     * page is a way to make the service do arbitrary work.
     */
    private static final int MAX_PAGE_SIZE = 200;

    /**
     * Milliseconds in a day, used to turn the inclusive start of today into the exclusive
     * start of tomorrow.
     */
    private static final long DAY_MILLIS = 24L * 60 * 60 * 1000;

    private final OrderService orderService;
    private final OrderBatchService orderBatchService;
    private final OrderDetailService orderDetailService;
    private final UserService userService;
    private final OrderPromotionService orderPromotionService;
    private final CustomerLoyaltyService customerLoyaltyService;
    private final MenuService menuService;
    private final OrderItemDiscountService orderItemDiscountService;
    private final OrderCustomerService orderCustomerService;
    private final TableMergeService tableMergeService;

    /**
     * Calculates the subtotal of the order based on the sum of its order detail amounts.
     *
     * @param order the order to calculate
     */
    @Override
    public void calculateSubtotal(Order order) {
        BigDecimal subTotal = order.getOrderDetails().stream()
                .map(orderDetail -> Optional.ofNullable(orderDetail.getAmount()).orElse(BigDecimal.ZERO))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        order.setSubTotal(subTotal);
    }

    /**
     * Sets the service charge for the order.
     * Currently set to zero; implement custom logic if applicable.
     *
     * @param order the order to calculate
     */
    @Override
    public void calculateServiceCharge(Order order) {
        // TODO: Implement service charge calculation if applicable
        order.setServiceChargeTotal(BigDecimal.ZERO);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public CalculatedOrder calculateDiscount(Order order, UserDto userDto, String username) {
        CalculatedOrder calculated = orderPromotionService.applyPromotions(order, userDto, username);
        calculateGrandTotal(order);
        return calculated;
    }

    /**
     * Sets the tax amount for the order.
     * Currently set to zero; implement custom logic if applicable.
     *
     * @param order     the order to update
     * @param orderDto  the input DTO
     */
    @Override
    public void calculateTax(Order order, OrderDto orderDto) {
        // TODO: Implement tax calculation logic if required
        order.setTaxTotal(BigDecimal.ZERO);
    }

    /**
     * Calculates the grand total based on subtotal, discount, tax, and service charge.
     *
     * @param order the order to update
     */
    @Override
    public void calculateGrandTotal(Order order) {
        BigDecimal subTotal = Optional.ofNullable(order.getSubTotal()).orElse(BigDecimal.ZERO);
        BigDecimal discountTotal = Optional.ofNullable(order.getDiscountTotal()).orElse(BigDecimal.ZERO);
        BigDecimal taxTotal = Optional.ofNullable(order.getTaxTotal()).orElse(BigDecimal.ZERO);
        BigDecimal serviceCharge = Optional.ofNullable(order.getServiceChargeTotal()).orElse(BigDecimal.ZERO);

        BigDecimal grandTotal = subTotal.subtract(discountTotal).add(taxTotal).add(serviceCharge);
        order.setGrandTotal(grandTotal);
    }

    /**
     * Converts {@link OrderDto} into {@link Order} and performs all business calculations.
     *
     * @param orderDto the DTO containing order details
     * @param username the username used to get user/store context
     * @return the calculated {@link Order}
     */
    @Override
    public Order calculate(OrderDto orderDto, String username) {
        return calculateWithPromotions(orderDto, username).order();
    }

    /**
     * {@inheritDoc}
     *
     * <p>The discount is priced by the menu service, not read from the request. The
     * {@code discount} field on {@link OrderDto} is accepted so existing clients keep
     * working, but is deliberately ignored: a client that could name its own discount
     * would not need a promotion engine at all.</p>
     */
    @Override
    public CalculatedOrder calculateWithPromotions(OrderDto orderDto, String username) {
        return calculateWithPromotions(orderDto, username, false, false);
    }

    /**
     * Converts {@link OrderDto} into {@link Order}, performs all business calculations,
     * and optionally claims a loyalty reward for the order.
     *
     * @param orderDto           the DTO containing order details
     * @param username           the username used to get user/store context
     * @param claimLoyaltyReward whether to attempt claiming a loyalty reward
     * @return the calculated {@link CalculatedOrder}
     */
    private CalculatedOrder calculateWithPromotions(OrderDto orderDto, String username,
                                                    boolean claimLoyaltyReward,
                                                    boolean reserveStock) {
        Order order = orderDto.toOrder();
        UserDto userDto = userService.getUserDetail(username);
        order.setStore(userDto.getStore());
        order.setOrderNo(orderService.generateOrderNo(order));
        order.setCustomerId(resolveCustomerId(orderDto));
        try {
            order.setOrderDetails(orderDetailService.populateOrderDetail(orderDto.getOrderDetailDtos(),
                    userDto.getStore().getId(), username, order.getOrderNo(), 0, reserveStock));

            calculateSubtotal(order);
            if (claimLoyaltyReward) {
                claimLoyaltyReward(order, userDto);
            }
            CalculatedOrder calculated = calculateDiscount(order, userDto, username);
            calculateTax(order, orderDto);
            calculateServiceCharge(order);
            calculateGrandTotal(order);

            return new CalculatedOrder(order, calculated.lineDiscounts(), calculated.totalDiscount());
        } catch (RuntimeException e) {
            if (reserveStock) {
                releaseInventory(order.getOrderNo(), username);
            }
            if (claimLoyaltyReward) {
                releaseLoyaltyReward(order);
            }
            throw e;
        }
    }

    /**
     * Confirms and persists a new order after performing calculations.
     *
     * @param orderDto the order input DTO
     * @param username the username used to get user/store context
     * @return the confirmed and persisted order
     */
    @Override
    public Order confirm(OrderDto orderDto, String username) {
        return confirm(orderDto, username, null);
    }

    /**
     * Confirms and persists a new order after performing calculations, applying
     * idempotency based on the supplied key.
     *
     * <p>When {@code idempotencyKey} is non-blank and an order already exists for
     * that key, the existing order is returned without creating a duplicate.
     * Otherwise the key is stored alongside the newly created order.</p>
     *
     * @param orderDto       the order input DTO
     * @param username       the username used to get user/store context
     * @param idempotencyKey the client-supplied idempotency key, may be {@code null}
     * @return the confirmed and persisted order
     */
    @Override
    public Order confirm(OrderDto orderDto, String username, String idempotencyKey) {
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            Order existing = orderService.findByIdempotencyKey(idempotencyKey);
            if (existing != null) {
                return existing;
            }
        }
        CalculatedOrder calculated = calculateWithPromotions(orderDto, username, true, true);
        Order order = calculated.order();
        order.setStatus(OrderStatus.CONFIRMED);
        order.setCreatedBy(username);
        Order persisted;
        try {
            persisted = orderService.insertWithIdempotency(order, idempotencyKey);
        } catch (RuntimeException e) {
            releaseInventory(order.getOrderNo(), username);
            releaseLoyaltyReward(order);
            throw e;
        }
        if (persisted == order) {
            recordPromotionAudit(calculated);
            recordCustomerSnapshot(persisted);
        } else {
            releaseLoyaltyReward(order);
            log.debug("Idempotency key {} replayed, not recording promotions again", idempotencyKey);
        }
        return persisted;
    }

    private void releaseInventory(String orderNo, String username) {
        try {
            menuService.releaseInventory(orderNo, username);
        } catch (RuntimeException e) {
            log.warn("Could not release inventory for order {}: {}", orderNo, e.getMessage());
        }
    }

    /**
     * Attempts to claim the best available loyalty reward for the customer on the order.
     * If a reward is successfully claimed, it is applied to the order.
     *
     * @param order   the order to apply the loyalty reward to
     * @param userDto the user context containing store and brand information
     */
    private void claimLoyaltyReward(Order order, UserDto userDto) {
        Integer customerId = order.getCustomerId();
        if (customerId == null || customerId <= 0 || order.getOrderNo() == null) {
            return;
        }
        Integer brandId = userDto == null || userDto.getStore() == null
                || userDto.getStore().getChain() == null ? null
                : userDto.getStore().getChain().getBrandId();
        CustomerLoyaltyService.ReservedReward reward =
                customerLoyaltyService.reserveBest(customerId, order.getOrderNo(), brandId);
        if (reward == null) {
            log.debug("No available loyalty voucher for customer {} on order {}",
                    customerId, order.getOrderNo());
            return;
        }
        log.info("Applied loyalty voucher {} for customer {} on order {}",
                reward.code(), customerId, order.getOrderNo());
        order.setVoucherCode(reward.code());
        order.setVoucherName(reward.name());
        order.setVoucherDiscountType(reward.discountType());
        order.setVoucherDiscountValue(reward.discountValue());
    }

    /**
     * Releases a previously claimed loyalty reward for the order, if any.
     *
     * @param order the order for which to release the loyalty reward
     */
    private void releaseLoyaltyReward(Order order) {
        if (order.getVoucherCode() != null) {
            customerLoyaltyService.release(order.getVoucherCode(), order.getOrderNo());
        }
    }

    /**
     * Appends a batch of order items to an existing order, ensuring idempotency.
     *
     * @param request        the request containing order ID and new order details
     * @param username       the username used to get user/store context
     * @param idempotencyKey the client-supplied idempotency key, may be {@code null}
     * @return the updated order with the new batch of items
     */
    @Override
    @Transactional(transactionManager = "transactionSQLTransactionManager")
    public Order appendBatch(OrderItemsRequestDto request, String username, String idempotencyKey) {
        Integer orderId = request == null ? null : request.getOrderId();
        if (orderId == null || orderId <= 0) {
            throw new BusinessBadRequestException("exception.order.id.badRequest.invalid", null);
        }
        if (ObjectUtils.isEmpty(request.getOrderDetailDtos())) {
            throw new BusinessBadRequestException("exception.order.batch.items.empty", null);
        }

        Order order = orderService.selectByPrimaryKey(orderId);
        CallerScope scope = CallerScopeContext.current();
        if (scope != null && !scope.isGlobal()) {
            Integer storeId = order.getStoreId();
            if (storeId == null || !scope.canAccessStore(storeId)) {
                throw new ScopeAccessDeniedException("Order is outside the caller's scope");
            }
        }
        if (order.getStatus() == OrderStatus.PAID || order.getStatus() == OrderStatus.VOID) {
            throw new BusinessBadRequestException("exception.order.batch.status.invalid", null);
        }
        if (orderBatchService.findByIdempotencyKey(orderId, idempotencyKey) != null) {
            return orderService.selectByIdWithPayment(orderId);
        }

        UserDto userDto = userService.getUserDetail(username);
        int nextBatchNumber = orderBatchService.selectByOrderId(orderId).stream()
                .map(OrderBatch::getBatchNumber)
                .filter(Objects::nonNull)
                .mapToInt(Integer::intValue)
                .max()
                .orElse(0) + 1;
        List<OrderDetail> newDetails = orderDetailService.populateOrderDetail(
                request.getOrderDetailDtos(), userDto.getStore().getId(), username,
                order.getOrderNo(), nextBatchNumber, true);
        Order batchOrder = new Order()
                .setStore(userDto.getStore())
                .setOrderDetails(newDetails);
        calculateSubtotal(batchOrder);
        CalculatedOrder calculated = orderPromotionService.applyPromotions(batchOrder, userDto, username);
        Date now = new Date(System.currentTimeMillis());
        OrderBatch batch = new OrderBatch()
                .setOrderId(orderId)
                .setBatchNumber(nextBatchNumber)
                .setStatus(OrderStatus.CONFIRMED.name())
                .setCreatedAt(now)
                .setCreatedBy(username)
                .setConfirmedAt(now)
                .setConfirmedBy(username);
        OrderBatch inserted;
        try {
            inserted = orderBatchService.insertWithIdempotency(batch, idempotencyKey);
        } catch (RuntimeException e) {
            menuService.releaseInventory(order.getOrderNo(), nextBatchNumber, username);
            throw e;
        }
        if (inserted != batch) {
            return orderService.selectByIdWithPayment(orderId);
        }

        for (OrderDetail detail : newDetails) {
            detail.setOrderId(orderId);
            detail.setOrderBatchId(inserted.getId());
            detail.setCreatedAt(now);
        }
        orderDetailService.insertBulk(newDetails);

        BigDecimal addedSubTotal = newDetails.stream()
                .map(detail -> Optional.ofNullable(detail.getAmount()).orElse(BigDecimal.ZERO))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        order.setSubTotal(Optional.ofNullable(order.getSubTotal()).orElse(BigDecimal.ZERO).add(addedSubTotal));
        order.setDiscountTotal(Optional.ofNullable(order.getDiscountTotal()).orElse(BigDecimal.ZERO)
                .add(Optional.ofNullable(calculated.totalDiscount()).orElse(BigDecimal.ZERO)));
        calculateServiceCharge(order);
        calculateGrandTotal(order);
        order.setUpdatedAt(now);
        orderService.updateByPrimaryKey(order);
        recordPromotionAudit(calculated);
        return orderService.selectByIdWithPayment(orderId);
    }

    /**
     * Records what each line was discounted by, now that the order lines have their IDs,
     * and hangs the recorded rows back on the lines they belong to.
     * <p>
     * The rows live in this service's own database, beside the lines they describe, so this
     * is a plain local write of what the menu service already priced. It still runs after
     * the insert rather than inside it: the audit rows need the generated line IDs, and a
     * failure here should not roll back a sale that has already been taken. The order row
     * remains authoritative, since its totals were priced before the insert.
     * <p>
     * The same rows are attached to the lines rather than left only in the table, so the
     * order handed back to the caller describes itself: which promotions hit which line,
     * alongside the customization choices already on it. A receipt printed straight from
     * this response would otherwise have to query the audit table to explain a discount.
     *
     * @param calculated the priced order and its line level discounts
     */
    private void recordPromotionAudit(CalculatedOrder calculated) {
        List<OrderItemDiscountSnapshotDto> snapshots = orderPromotionService.toSnapshots(calculated);
        if (snapshots.isEmpty()) {
            return;
        }
        List<OrderItemDiscount> recorded = orderItemDiscountService.recordSnapshot(snapshots);
        attachDiscountsToLines(calculated.order(), recorded);
    }

    /**
     * Puts each recorded discount on the line it was taken off, matched on the line ID the
     * audit rows are keyed by.
     * <p>
     * A row whose line cannot be found is left off rather than dumped on the first line:
     * mislabelling a discount is worse than omitting it, and the row stays in the table
     * either way.
     *
     * @param order     the persisted order, whose lines now carry their generated IDs
     * @param discounts the discount rows just recorded
     */
    private static void attachDiscountsToLines(Order order, List<OrderItemDiscount> discounts) {
        if (ObjectUtils.isEmpty(discounts) || order == null) {
            return;
        }
        for (OrderDetail orderDetail : nullSafe(order.getOrderDetails())) {
            for (OrderDetailSku orderDetailSku : nullSafe(orderDetail.getOrderDetailSkus())) {
                List<OrderItemDiscount> forLine = discounts.stream()
                        .filter(discount -> orderDetailSku.getId() != null
                                && orderDetailSku.getId().longValue() == discount.getOrderItemId())
                        .toList();
                if (!forLine.isEmpty()) {
                    orderDetailSku.setDiscounts(forLine);
                }
            }
        }
    }

    private static <T> List<T> nullSafe(List<T> values) {
        return values == null ? Collections.emptyList() : values;
    }

    /**
     * Records who the sale was made to, now that the order has an ID to hang it on.
     * <p>
     * A walk-in sale writes nothing: there is no customer to describe, and a row of nulls
     * would be a record of nothing. Like the promotion audit this only runs for a genuinely
     * new order, so a replayed confirmation cannot append a second history row.
     */
    private void recordCustomerSnapshot(Order order) {
        OrderCustomer snapshot = orderCustomerService.record(order);
        if (snapshot == null) {
            log.debug("Order {} is a walk-in sale, no customer snapshot recorded", order.getOrderNo());
        }
    }

    /**
     * Decides the customer a sale belongs to.
     * <p>
     * A client may name a customer or leave the field empty for a walk-in. The absence of
     * a customer is recorded as {@code -1}, the value the orders table has always used, so
     * existing queries that filter on it keep working. It used to be written
     * unconditionally, which threw away the customer on every single sale.
     *
     * @param orderDto the incoming order
     * @return the customer's ID, or {@code -1} when the sale names no customer
     */
    private static int resolveCustomerId(OrderDto orderDto) {
        Integer customerId = orderDto.getCustomerId();
        return customerId == null || customerId < 0 ? WALK_IN_CUSTOMER_ID : customerId;
    }

    /**
     * Performs calculations for order printing (e.g., before sending to a printer).
     * Does not persist the order.
     *
     * @param orderDto the order input DTO
     * @param username the username used to get user/store context
     * @return the calculated order
     */
    @Override
    public Order print(OrderDto orderDto, String username) {
        return calculate(orderDto, username);
    }

    /**
     * Voids an order by setting its status to {@link OrderStatus#VOID}.
     *
     * @param orderId  the ID of the order to void
     * @param username the username used to get user/store context
     * @return the updated order
     */
    @Override
    public Order voidOrder(Integer orderId, String username) {
        Order order = orderService.selectByPrimaryKey(orderId);
        order.setStatus(OrderStatus.VOID);
        order.setUpdatedAt(new Date(System.currentTimeMillis()));
        orderService.voidOrderById(order);
        orderBatchService.voidByOrderId(orderId);
        releaseLoyaltyReward(order);
        releaseInventory(order.getOrderNo(), username);
        return order;
    }

    /**
     * Retrieves an order by its ID, ensuring the caller has access to the store.
     *
     * @param orderId the ID of the order to retrieve
     * @param scope   the caller's scope for access control
     * @return the order if found and accessible
     * @throws BusinessBadRequestException if the order ID is invalid
     * @throws ScopeAccessDeniedException  if the order is outside the caller's scope
     */
    @Override
    public Order getOrderById(Integer orderId, CallerScope scope) {
        if (orderId == null || orderId <= 0) {
            throw new BusinessBadRequestException("exception.order.id.badRequest.invalid", null);
        }
        Order order = orderService.selectByIdWithPayment(orderId);
        if (scope != null && !scope.isGlobal()) {
            Integer storeId = order.getStoreId();
            if (storeId == null || !scope.canAccessStore(storeId)) {
                throw new ScopeAccessDeniedException("Order is outside the caller's scope");
            }
        }
        return order;
    }

    /**
     * Retrieves the list of orders for the current day based on the authenticated store.
     *
     * @param username the username used to determine the store and time zone
     * @return list of today's orders for the store
     */
    @Override
    public List<Order> getDailyListByStore(String username) {
        UserDto userDto = userService.getUserDetail(username);
        ZoneId zoneId = ZoneId.of(userDto.getStore().getTimeZone());

        Timestamp[] dailyRange = getDailyTimeRange(zoneId);

        Timestamp from = dailyRange[0];
        Timestamp until = dailyRange[1];

        return orderService.selectByStoreId(userDto.getStore().getId(), from, until);
    }

    @Override
    public List<Order> getTableOrders(String username, String tableNumber) {
        if (tableNumber == null || tableNumber.isBlank()) {
            return List.of();
        }
        UserDto userDto = userService.getUserDetail(username);
        Integer storeId = userDto.getStore().getId();
        ZoneId zoneId = ZoneId.of(userDto.getStore().getTimeZone());
        Timestamp[] dailyRange = getDailyTimeRange(zoneId);
        TableMergeGroup group = tableMergeService.resolveGroup(storeId, tableNumber);
        return loadTableOrders(storeId, group, dailyRange);
    }

    @Override
    public TableOrdersResponse getTableOrdersResponse(String username, String tableNumber) {
        if (tableNumber == null || tableNumber.isBlank()) {
            return new TableOrdersResponse()
                    .setOrders(List.of())
                    .setRunningTotal(BigDecimal.ZERO)
                    .setMemberTableNumbers(List.of());
        }
        UserDto userDto = userService.getUserDetail(username);
        Integer storeId = userDto.getStore().getId();
        ZoneId zoneId = ZoneId.of(userDto.getStore().getTimeZone());
        Timestamp[] dailyRange = getDailyTimeRange(zoneId);
        TableMergeGroup group = tableMergeService.resolveGroup(storeId, tableNumber);
        List<Order> orders = loadTableOrders(storeId, group, dailyRange);
        BigDecimal runningTotal = orders.stream()
                .filter(Objects::nonNull)
                .filter(order -> order.getStatus() != OrderStatus.PAID
                        && order.getStatus() != OrderStatus.VOID)
                .map(order -> order.getGrandTotal() == null ? BigDecimal.ZERO : order.getGrandTotal())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new TableOrdersResponse()
                .setOrders(orders)
                .setRunningTotal(runningTotal)
                .setMasterTableNumber(group.getMasterTableNumber())
                .setMemberTableNumbers(group.getMemberTableNumbers());
    }

    /**
     * Loads orders for a specific table or group of merged tables within the daily time range.
     *
     * @param storeId    the ID of the store
     * @param group      the table merge group containing the master and member table numbers
     * @param dailyRange the start and end timestamps for the current day
     * @return list of orders for the specified table(s)
     */
    private List<Order> loadTableOrders(Integer storeId, TableMergeGroup group, Timestamp[] dailyRange) {
        List<Integer> ids = orderService.selectIdsByTableNumbers(
                        storeId, group.getTableNumbers(), dailyRange[0], dailyRange[1])
                .stream()
                .filter(Objects::nonNull)
                .toList();
        if (ids.isEmpty()) {
            return List.of();
        }
        Map<Integer, Order> ordersById = orderService.selectByIds(ids).stream()
                .filter(Objects::nonNull)
                .collect(Collectors.toMap(Order::getId, Function.identity(), (left, right) -> left));
        return ids.stream()
                .map(ordersById::get)
                .filter(Objects::nonNull)
                .toList();
    }

    /**
     * {@inheritDoc}
     * <p>
     * The end of "today" is exclusive rather than 23:59:59, so an order confirmed in the
     * final second of the day — which a datetime with fractional seconds can hold — is not
     * dropped from the list.
     */
    @Override
    public OrderPage getDailyPageByStore(String username, Integer beforeId, Integer limit, String orderType) {
        UserDto userDto = userService.getUserDetail(username);
        ZoneId zoneId = ZoneId.of(userDto.getStore().getTimeZone());

        Timestamp[] dailyRange = getDailyTimeRange(zoneId);
        Timestamp from = dailyRange[0];
        Timestamp untilExclusive = new Timestamp(dailyRange[0].getTime() + DAY_MILLIS);

        int size = limit == null || limit <= 0
                ? DEFAULT_PAGE_SIZE
                : Math.min(limit, MAX_PAGE_SIZE);

        // One extra row is asked for, purely to learn whether another page exists without a
        // second counting query. It is dropped before answering.
        List<Order> fetched = orderService.selectByStoreIdPaged(
                userDto.getStore().getId(), from, untilExclusive, beforeId, size + 1,
                OrderType.storeServiceTypesIdOf(orderType));

        boolean hasMore = fetched.size() > size;
        List<Order> page = hasMore ? fetched.subList(0, size) : fetched;
        Integer nextCursor = null;
        if (hasMore && !page.isEmpty()) {
            Order last = page.get(page.size() - 1);
            nextCursor = last == null ? null : last.getId();
        }
        return new OrderPage()
                .setOrders(page)
                .setHasMore(hasMore)
                .setNextCursor(nextCursor);
    }
}
