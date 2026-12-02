package com.harmoni.pos.order.business.service;

import com.harmoni.pos.order.component.CallerScope;
import com.harmoni.pos.order.model.CalculatedOrder;
import com.harmoni.pos.order.model.Order;
import com.harmoni.pos.order.model.OrderPage;
import com.harmoni.pos.order.model.dto.OrderDto;
import com.harmoni.pos.order.model.dto.OrderItemsRequestDto;
import com.harmoni.pos.order.model.dto.TableOrdersResponse;
import com.harmoni.pos.order.model.dto.UserDto;

import java.util.List;

/**
 * {@code OrderBusinessService} defines the business logic operations
 * related to order lifecycle management, such as calculations,
 * confirmation, voiding, and retrieving daily orders.
 */
public interface OrderBusinessService {

    /**
     * Calculates the subtotal based on order details' individual amounts.
     *
     * @param order the order for which the subtotal should be calculated
     */
    void calculateSubtotal(Order order);

    /**
     * Calculates the service charge and sets it on the order.
     * Default implementation sets it to zero unless overridden.
     *
     * @param order the order to calculate the service charge for
     */
    void calculateServiceCharge(Order order);

    /**
     * Prices the order's lines against the promotion catalogue and sets the resulting
     * discount on the order, then recalculates the grand total.
     * <p>
     * The discount comes from the menu service, which owns the promotions. Nothing the
     * client submitted is consulted, so a client cannot choose its own discount.
     *
     * @param order    the order to apply the discount to
     * @param userDto  the acting operator, used for the store and its time zone
     * @param username the operator the sale is being made for
     * @return the order together with the discount granted on each line
     */
    CalculatedOrder calculateDiscount(Order order, UserDto userDto, String username);

    /**
     * Calculates and applies tax to the order.
     * Default implementation sets it to zero unless overridden.
     *
     * @param order     the order object to apply tax to
     * @param orderDto  the source DTO which may affect tax calculation
     */
    void calculateTax(Order order, OrderDto orderDto);

    /**
     * Calculates and sets the grand total of the order.
     * Includes subtotal, tax, service charge, and subtracts discount.
     *
     * @param order the order to calculate the grand total for
     */
    void calculateGrandTotal(Order order);

    /**
     * Performs a full calculation and preparation of an order from the given DTO.
     * Populates store, customer, order number, details, and all totals.
     *
     * @param orderDto the DTO containing the incoming order data
     * @param username the username used for fetching user/store context
     * @return the fully calculated {@link Order}
     */
    Order calculate(OrderDto orderDto, String username);

    /**
     * Performs a full calculation and keeps hold of the promotion discount granted on each
     * line, for {@link #confirm(OrderDto, String, String)} to record once the order rows
     * exist.
     *
     * @param orderDto the DTO containing the incoming order data
     * @param username the username used for fetching user/store context
     * @return the calculated order and its per line promotion discount
     */
    CalculatedOrder calculateWithPromotions(OrderDto orderDto, String username);

    /**
     * Finalizes and persists the given order as a confirmed order.
     *
     * @param orderDto the DTO containing the order data to confirm
     * @param username the username used for user/store validation
     * @return the confirmed {@link Order}
     */
    Order confirm(OrderDto orderDto, String username);

    /**
     * Finalizes and persists the given order as a confirmed order, applying
     * idempotency based on the supplied key.
     *
     * <p>If {@code idempotencyKey} is non-null and an order with that key already
     * exists, the existing order is returned and no new order is created. Otherwise
     * the key is stored with the newly created order.</p>
     *
     * @param orderDto       the DTO containing the order data to confirm
     * @param username       the username used for user/store validation
     * @param idempotencyKey the client-supplied idempotency key, may be {@code null}
     * @return the confirmed {@link Order}
     */
    Order confirm(OrderDto orderDto, String username, String idempotencyKey);

    Order appendBatch(OrderItemsRequestDto request, String username, String idempotencyKey);

    /**
     * Prepares an order for printing purposes without saving it.
     *
     * @param orderDto the DTO containing the order data
     * @param username the username used for user/store validation
     * @return the prepared {@link Order} with totals populated
     */
    Order print(OrderDto orderDto, String username);

    /**
     * Marks an order as void (canceled).
     *
     * @param orderId  the ID of the order to void
     * @param username the username used for authorization
     * @return the voided {@link Order}
     */
    Order voidOrder(Integer orderId, String username);

    /**
     * Retrieves one order with its lines and payment, restricted to the caller's store scope.
     *
     * @param orderId the order id, must be positive
     * @param scope   the caller's resolved store scope
     * @return the full order
     */
    Order getOrderById(Integer orderId, CallerScope scope);

    /**
     * Retrieves a list of confirmed orders for the current store for the current day.
     *
     * @param username the username used to determine the store and time zone
     * @return a list of today's orders for the store
     */
    List<Order> getDailyListByStore(String username);

    List<Order> getTableOrders(String username, String tableNumber);

    TableOrdersResponse getTableOrdersResponse(String username, String tableNumber);

    /**
     * One page of the current store's orders for the current day, newest first.
     * <p>
     * The cursor is the id of the last order the caller already has. Passing it back as
     * {@code beforeId} returns the orders older than that one, which is what makes the
     * list appendable without repeating or skipping rows while new orders are being taken.
     *
     * @param username the username used to determine the store and time zone
     * @param beforeId return only orders older than this id; {@code null} for the first page
     * @param limit    the most orders to return, clamped to the allowed range
     * @param orderType the order-type code to scope to, or {@code null} for all channels
     * @return the page, newest first
     */
    OrderPage getDailyPageByStore(String username, Integer beforeId, Integer limit, String orderType);
}
