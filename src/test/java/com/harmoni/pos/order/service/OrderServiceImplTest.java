package com.harmoni.pos.order.service;

import com.harmoni.pos.order.exception.BusinessNoContentRequestException;
import com.harmoni.pos.order.mapper.OrderMapper;
import com.harmoni.pos.order.mapper.OrderTransactionOutboxMapper;
import com.harmoni.pos.order.model.Order;
import com.harmoni.pos.order.model.OrderBatch;
import com.harmoni.pos.order.model.OrderDetail;
import com.harmoni.pos.order.model.OrderDetailComboSelection;
import com.harmoni.pos.order.model.OrderDetailCustomization;
import com.harmoni.pos.order.model.OrderDetailCustomizationOption;
import com.harmoni.pos.order.model.OrderDetailSku;
import com.harmoni.pos.order.model.OrderTransactionOutbox;
import com.harmoni.pos.order.model.dto.StoreDto;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServiceImplTest {

    @Mock
    private OrderMapper orderMapper;

    @Mock
    private OrderDetailService orderDetailService;

    @Mock
    private OrderDetailCustomizationService orderDetailCustomizationService;

    @Mock
    private OrderDetailComboSelectionService orderDetailComboSelectionService;

    @Mock
    private OrderTransactionOutboxMapper outboxMapper;

    @Mock
    private OrderBatchService orderBatchService;

    @InjectMocks
    private OrderServiceImpl orderService;

    @Test
    void generateOrderNo_shouldReturnFormattedOrderNumber() {
        var store = new StoreDto().setId(1);
        var order = new Order().setStore(store);

        String orderNo = orderService.generateOrderNo(order);

        assertNotNull(orderNo);
        assertTrue(orderNo.startsWith("ORD1-"));
    }

    @Test
    void deleteByPrimaryKey_shouldReturnAffectedRows() {
        when(orderMapper.deleteByPrimaryKey(1)).thenReturn(1);

        int result = orderService.deleteByPrimaryKey(1);

        assertEquals(1, result);
        verify(orderMapper).deleteByPrimaryKey(1);
    }

    @Test
    void insert_shouldSetTimestampsAndDelegateToDetailService() {
        var orderDetail = new OrderDetail()
                .setId(1);
        var order = new Order()
                .setId(1)
                .setOrderDetails(List.of(orderDetail));
        stubBatchInsert();
        when(orderMapper.insert(order)).thenReturn(1);

        int result = orderService.insert(order);

        assertEquals(1, result);
        assertNotNull(order.getCreatedAt());
        assertNotNull(orderDetail.getCreatedAt());
        assertEquals(order.getId(), orderDetail.getOrderId());
        verify(orderDetailService).insertBulk(order.getOrderDetails());
    }

    @Test
    void insert_shouldCreateConfirmedBatchOneAndTagDetails() {
        var detail = new OrderDetail().setId(1);
        var order = new Order()
                .setId(7)
                .setCreatedBy("cashier")
                .setOrderDetails(List.of(detail));
        stubBatchInsert();
        when(orderMapper.insert(order)).thenReturn(1);

        orderService.insert(order);

        ArgumentCaptor<OrderBatch> captor = ArgumentCaptor.forClass(OrderBatch.class);
        verify(orderBatchService).insert(captor.capture());
        OrderBatch batch = captor.getValue();
        assertEquals(7, batch.getOrderId().intValue());
        assertEquals(1, batch.getBatchNumber().intValue());
        assertEquals("CONFIRMED", batch.getStatus());
        assertEquals("cashier", batch.getCreatedBy());
        assertEquals("cashier", batch.getConfirmedBy());
        assertNotNull(batch.getConfirmedAt());
        assertEquals(500, detail.getOrderBatchId().intValue());
    }

    @Test
    void selectByPrimaryKey_whenFound_shouldReturnOrder() {
        var expected = new Order().setId(1);
        when(orderMapper.selectByPrimaryKey(1)).thenReturn(expected);

        Order actual = orderService.selectByPrimaryKey(1);

        assertEquals(expected, actual);
    }

    @Test
    void selectByPrimaryKey_whenNotFound_shouldThrowException() {
        when(orderMapper.selectByPrimaryKey(1)).thenReturn(null);

        assertThrows(BusinessNoContentRequestException.class,
                () -> orderService.selectByPrimaryKey(1));
    }

    @Test
    void selectByStoreId_shouldReturnOrders() {
        var from = Timestamp.valueOf(LocalDateTime.now().minusDays(1));
        var until = Timestamp.valueOf(LocalDateTime.now());
        var expected = List.of(new Order().setId(1));
        when(orderMapper.selectByStoreId(1, from, until)).thenReturn(expected);

        List<Order> actual = orderService.selectByStoreId(1, from, until);

        assertEquals(expected, actual);
    }

    @Test
    void selectIdsByTableNumber_shouldDelegate() {
        var from = Timestamp.valueOf(LocalDateTime.now().minusDays(1));
        var until = Timestamp.valueOf(LocalDateTime.now());
        var expected = List.of(2, 1);
        when(orderMapper.selectIdsByTableNumber(1, "2", from, until)).thenReturn(expected);

        List<Integer> actual = orderService.selectIdsByTableNumber(1, "2", from, until);

        assertEquals(expected, actual);
    }

    @Test
    void selectIdsByTableNumber_shouldRejectBlankTableNumber() {
        assertTrue(orderService.selectIdsByTableNumber(1, " ", null, null).isEmpty());
        verifyNoInteractions(orderMapper);
    }

    @Test
    void selectByStoreId_shouldFetchBatchesForAllOrdersInOneCall() {
        var from = Timestamp.valueOf(LocalDateTime.now().minusDays(1));
        var until = Timestamp.valueOf(LocalDateTime.now());
        var first = new Order().setId(1);
        var second = new Order().setId(2);
        when(orderMapper.selectByStoreId(1, from, until)).thenReturn(List.of(first, second));
        when(orderBatchService.selectByOrderIds(List.of(1, 2))).thenReturn(List.of(
                new OrderBatch().setOrderId(1).setBatchNumber(1),
                new OrderBatch().setOrderId(2).setBatchNumber(1),
                new OrderBatch().setOrderId(2).setBatchNumber(2)));

        orderService.selectByStoreId(1, from, until);

        verify(orderBatchService).selectByOrderIds(List.of(1, 2));
        verify(orderBatchService, never()).selectByOrderId(any());
        assertEquals(1, first.getOrderBatches().size());
        assertEquals(2, second.getOrderBatches().size());
        assertEquals(2, second.getOrderBatches().get(1).getBatchNumber().intValue());
    }

    @Test
    void updateByPrimaryKey_shouldReturnAffectedRows() {
        var order = new Order().setId(1);
        when(orderMapper.updateByPrimaryKey(order)).thenReturn(1);

        int result = orderService.updateByPrimaryKey(order);

        assertEquals(1, result);
    }

    @Test
    void voidOrderById_shouldReturnAffectedRows() {
        var order = new Order().setId(1);
        when(orderMapper.voidById(order)).thenReturn(1);

        int result = orderService.voidOrderById(order);

        assertEquals(1, result);
    }

    @Test
    void insertWithIdempotency_whenKeyNull_shouldInsertNormally() {
        var order = new Order()
                .setId(1)
                .setOrderDetails(List.of(new OrderDetail().setId(1)));
        stubBatchInsert();
        when(orderMapper.insert(order)).thenReturn(1);

        Order result = orderService.insertWithIdempotency(order, null);

        assertEquals(1, result.getId().intValue());
        assertNull(result.getIdempotencyKey());
        verify(orderMapper).insert(order);
        verify(orderDetailService).insertBulk(any());
    }

    @Test
    void insertWithIdempotency_shouldNotRecordTheTransactionEvent() {
        var detail = new OrderDetail().setId(1).setProductId(7).setAmount(new BigDecimal("12.50"));
        var order = new Order()
                .setId(42)
                .setCustomerId(9)
                .setStoreId(3)
                .setGrandTotal(new BigDecimal("12.50"))
                .setOrderDetails(List.of(detail));
        stubBatchInsert();
        when(orderMapper.insert(order)).thenReturn(1);

        orderService.insertWithIdempotency(order, null);

        verify(outboxMapper, never()).insert(any());
    }

    @Test
    void recordPaidEvent_shouldWriteThePaidPayload() {
        var detail = new OrderDetail().setId(1).setProductId(7).setAmount(new BigDecimal("12.50"));
        var order = new Order()
                .setId(42)
                .setOrderNo("ORD-42")
                .setCustomerId(9)
                .setStoreId(3)
                .setGrandTotal(new BigDecimal("12.50"))
                .setVoucherCode("LOYAL-1")
                .setOrderDetails(List.of(detail));

        orderService.recordPaidEvent(order, new java.util.Date(), 1);

        ArgumentCaptor<OrderTransactionOutbox> captor = ArgumentCaptor.forClass(OrderTransactionOutbox.class);
        verify(outboxMapper).insert(captor.capture());
        assertTrue(captor.getValue().getPayload().contains("\"voucherCode\":\"LOYAL-1\""));
        assertTrue(captor.getValue().getPayload().contains("\"orderNo\":\"ORD-42\""));
    }

    @Test
    void insertWithIdempotency_whenKeyPresentAndNoExisting_shouldInsertWithKey() {
        var order = new Order()
                .setId(1)
                .setOrderDetails(List.of(new OrderDetail().setId(1)));
        when(orderMapper.selectByIdempotencyKey("idem-1")).thenReturn(null);
        stubBatchInsert();
        when(orderMapper.insert(order)).thenReturn(1);

        Order result = orderService.insertWithIdempotency(order, "idem-1");

        assertEquals("idem-1", result.getIdempotencyKey());
        verify(orderMapper).insert(order);
    }

    @Test
    void insertWithIdempotency_whenKeyPresentAndExisting_shouldReturnExisting() {
        var existing = new Order().setId(99).setOrderNo("EXISTING");
        var newOrder = new Order()
                .setOrderDetails(List.of(new OrderDetail().setId(1)));
        when(orderMapper.selectByIdempotencyKey("idem-1")).thenReturn(existing);

        Order result = orderService.insertWithIdempotency(newOrder, "idem-1");

        assertEquals(99, result.getId().intValue());
        assertEquals("EXISTING", result.getOrderNo());
        verify(orderMapper, never()).insert(any());
        verify(outboxMapper, never()).insert(any());
    }

    @Test
    void insertWithIdempotency_whenDuplicateKeyOnInsert_shouldReturnExistingOrder() {
        var existing = new Order().setId(99).setOrderNo("EXISTING");
        var newOrder = new Order()
                .setOrderDetails(List.of(new OrderDetail().setId(1)));
        when(orderMapper.selectByIdempotencyKey("idem-1")).thenReturn(null, existing);
        when(orderMapper.insert(newOrder)).thenThrow(new DuplicateKeyException("Duplicate"));

        Order result = orderService.insertWithIdempotency(newOrder, "idem-1");

        assertEquals(99, result.getId().intValue());
        assertEquals("EXISTING", result.getOrderNo());
    }

    @Test
    void insertWithIdempotency_whenBlankKey_shouldTreatAsNull() {
        var order = new Order()
                .setId(1)
                .setOrderDetails(List.of(new OrderDetail().setId(1)));
        stubBatchInsert();
        when(orderMapper.insert(order)).thenReturn(1);

        Order result = orderService.insertWithIdempotency(order, "   ");

        assertNull(result.getIdempotencyKey());
        verify(orderMapper, never()).selectByIdempotencyKey(any());
        verify(orderMapper).insert(order);
    }

    private void stubBatchInsert() {
        when(orderBatchService.insert(any(OrderBatch.class))).thenAnswer(invocation -> {
            OrderBatch batch = invocation.getArgument(0);
            batch.setId(500);
            return batch;
        });
    }

    private static Order orderWithDetails(int orderId, Integer... detailIds) {
        var details = java.util.Arrays.stream(detailIds)
                .map(detailId -> new OrderDetail().setId(detailId))
                .toList();
        return new Order()
                .setId(orderId)
                .setOrderDetails(details);
    }

    private static OrderDetailCustomization customizationOnSku(Integer detailId, Integer skuId, Integer optionId) {
        return customizationOn(detailId, optionId).setOrderDetailSkuId(skuId);
    }

    private static OrderDetailCustomization customizationOn(Integer detailId, Integer optionId) {
        var option = new OrderDetailCustomizationOption()
                .setCustomizationOptionsId(optionId)
                .setCustomizationOptionName("Large")
                .setPrice(new BigDecimal("1.50"))
                .setAmount(new BigDecimal("3.00"));
        return new OrderDetailCustomization()
                .setCustomizationId(1)
                .setCustomizationName("Size")
                .setOrderDetailId(detailId)
                .setOptions(List.of(option));
    }

    /**
     * An order read back has to say what the customer chose. Without this the detail comes back
     * bare and a receipt printed from it is not the sale that was taken.
     */
    @Test
    void selectByPrimaryKey_shouldPutEachDetailsChoicesBackOnThatDetail() {
        var order = orderWithDetails(7, 900, 901);
        when(orderMapper.selectByPrimaryKey(7)).thenReturn(order);
        when(orderDetailCustomizationService.getByOrderDetailIds(List.of(900, 901)))
                .thenReturn(List.of(customizationOn(900, 101), customizationOn(901, 102)));

        Order result = orderService.selectByPrimaryKey(7);

        List<OrderDetail> details = result.getOrderDetails();
        assertEquals(1, details.get(0).getCustomizations().size());
        assertEquals(101, details.get(0).getCustomizations().get(0).getOptions().get(0).getCustomizationOptionsId().intValue());
        assertEquals(1, details.get(1).getCustomizations().size());
        assertEquals(102, details.get(1).getCustomizations().get(0).getOptions().get(0).getCustomizationOptionsId().intValue());
    }

    @Test
    void selectByStoreId_shouldPutEachDetailsChoicesBackOnThatDetail() {
        var order = orderWithDetails(7, 900);
        when(orderMapper.selectByStoreId(eq(1), any(), any())).thenReturn(List.of(order));
        when(orderDetailCustomizationService.getByOrderDetailIds(List.of(900)))
                .thenReturn(List.of(customizationOn(900, 101)));

        List<Order> result = orderService.selectByStoreId(1, Timestamp.valueOf("2026-01-01 00:00:00"),
                Timestamp.valueOf("2026-01-02 00:00:00"));

        assertEquals(1, result.get(0).getOrderDetails().get(0).getCustomizations().size());
    }

    /**
     * A product read back with two variants keeps each variant's choices on its own line.
     * Grouping only by detail put both Temperature options on the product, so a receipt
     * could not say which cup was hot and which was iced.
     */
    @Test
    void selectByPrimaryKey_shouldReconnectEachChoiceToItsSkuLine() {
        var big = new OrderDetailSku().setId(9001).setSkuId(100).setSkuName("Big");
        var regular = new OrderDetailSku().setId(9002).setSkuId(200).setSkuName("Regular");
        var detail = new OrderDetail().setId(900).setOrderDetailSkus(List.of(big, regular));
        var order = new Order().setId(7).setOrderDetails(List.of(detail));
        when(orderMapper.selectByPrimaryKey(7)).thenReturn(order);
        when(orderDetailCustomizationService.getByOrderDetailIds(List.of(900)))
                .thenReturn(List.of(customizationOnSku(900, 9001, 12), customizationOnSku(900, 9002, 11)));

        Order result = orderService.selectByPrimaryKey(7);

        List<OrderDetailCustomization> choices = result.getOrderDetails().get(0).getCustomizations();
        assertEquals(2, choices.size());
        assertSame(big, choices.get(0).getOrderDetailSku());
        assertSame(regular, choices.get(1).getOrderDetailSku());
        assertEquals(9001, choices.get(0).getOrderDetailSkuId().intValue());
        assertEquals(9002, choices.get(1).getOrderDetailSkuId().intValue());
    }

    @Test
    void selectByPrimaryKey_shouldAttachComboSelectionsToTheirDetailAndSkuLine() {
        var comboLine = new OrderDetailSku().setId(9001).setSkuId(100).setSkuName("Paket");
        var detail = new OrderDetail().setId(900).setOrderDetailSkus(List.of(comboLine));
        var order = new Order().setId(7).setOrderDetails(List.of(detail));
        when(orderMapper.selectByPrimaryKey(7)).thenReturn(order);
        when(orderDetailCustomizationService.getByOrderDetailIds(List.of(900))).thenReturn(List.of());
        when(orderDetailComboSelectionService.getByOrderDetailIds(List.of(900))).thenReturn(List.of(
                new OrderDetailComboSelection().setOrderDetailId(900).setOrderDetailSkuId(9001)
                        .setGroupId(10).setGroupName("Side")
                        .setComponentProductId(20).setComponentProductName("Fries")
                        .setComponentSkuId(30).setComponentSkuName("Regular")
                        .setQuantity(2).setExtraCharge(new BigDecimal("1000"))));

        Order result = orderService.selectByPrimaryKey(7);

        List<OrderDetailComboSelection> selections = result.getOrderDetails().get(0).getComboSelections();
        assertEquals(1, selections.size());
        assertEquals("Side", selections.get(0).getGroupName());
        assertSame(comboLine, selections.get(0).getOrderDetailSku());
        assertEquals(9001, selections.get(0).getOrderDetailSkuId().intValue());
    }

    @Test
    void selectByPrimaryKey_shouldStillAttachCustomizationsWhenThereAreNoComboSelections() {
        var order = orderWithDetails(7, 900);
        when(orderMapper.selectByPrimaryKey(7)).thenReturn(order);
        when(orderDetailCustomizationService.getByOrderDetailIds(List.of(900)))
                .thenReturn(List.of(customizationOn(900, 101)));
        when(orderDetailComboSelectionService.getByOrderDetailIds(List.of(900))).thenReturn(List.of());

        Order result = orderService.selectByPrimaryKey(7);

        assertEquals(1, result.getOrderDetails().get(0).getCustomizations().size());
        assertNull(result.getOrderDetails().get(0).getComboSelections());
    }

    @Test
    void aChoiceFromBeforeTheLineLinkShouldStayOnTheProductAndNotBeGuessed() {
        var sku = new OrderDetailSku().setId(9001).setSkuId(100);
        var detail = new OrderDetail().setId(900).setOrderDetailSkus(List.of(sku));
        var order = new Order().setId(7).setOrderDetails(List.of(detail));
        when(orderMapper.selectByPrimaryKey(7)).thenReturn(order);
        when(orderDetailCustomizationService.getByOrderDetailIds(List.of(900)))
                .thenReturn(List.of(customizationOn(900, 101)));

        Order result = orderService.selectByPrimaryKey(7);

        OrderDetailCustomization choice = result.getOrderDetails().get(0).getCustomizations().get(0);
        assertNull(choice.getOrderDetailSkuId());
        assertNull(choice.getOrderDetailSku());
    }

    /**
     * The field is NON_NULL, so a plain detail has to come back with nothing on it rather than
     * an empty list. An empty list would claim the detail was checked and had no choices, which
     * is not the same as saying nothing about it.
     */    /**
     * The field is NON_NULL, so a plain detail has to come back with nothing on it rather than
     * an empty list. An empty list would claim the detail was checked and had no choices, which
     * is not the same as saying nothing about it.
     */
    @Test
    void aDetailWithNoChoicesShouldBeLeftUnsetRatherThanGivenAnEmptyList() {
        var order = orderWithDetails(7, 900, 901);
        when(orderMapper.selectByPrimaryKey(7)).thenReturn(order);
        when(orderDetailCustomizationService.getByOrderDetailIds(List.of(900, 901)))
                .thenReturn(List.of(customizationOn(900, 101)));

        Order result = orderService.selectByPrimaryKey(7);

        List<OrderDetail> details = result.getOrderDetails();
        assertNull(details.get(1).getCustomizations());
    }

    /**
     * The order mapper joins to details but not to the choices, because that join multiplies
     * rows by the number of choices on a detail. They are fetched per order rather than per
     * detail so a large order is one extra query instead of one per customised detail.
     */
    @Test
    void everyDetailsChoicesShouldBeFetchedInOneCall() {
        var order = orderWithDetails(7, 900, 901, 902);
        when(orderMapper.selectByPrimaryKey(7)).thenReturn(order);
        when(orderDetailCustomizationService.getByOrderDetailIds(any())).thenReturn(List.of());

        orderService.selectByPrimaryKey(7);

        ArgumentCaptor<List<Integer>> captor = ArgumentCaptor.forClass(List.class);
        verify(orderDetailCustomizationService).getByOrderDetailIds(captor.capture());
        assertEquals(List.of(900, 901, 902), captor.getValue());
    }

    @Test
    void anOrderWithNoDetailsShouldNotQueryForChoicesAtAll() {
        var order = new Order().setId(7);
        when(orderMapper.selectByPrimaryKey(7)).thenReturn(order);

        orderService.selectByPrimaryKey(7);

        verify(orderDetailCustomizationService, never()).getByOrderDetailIds(any());
    }

    @Test
    void findByIdempotencyKey_shouldPutTheDetailsChoicesBackToo() {
        var order = orderWithDetails(7, 900);
        when(orderMapper.selectByIdempotencyKey("idem-1")).thenReturn(order);
        when(orderDetailCustomizationService.getByOrderDetailIds(List.of(900)))
                .thenReturn(List.of(customizationOn(900, 101)));

        Order result = orderService.findByIdempotencyKey("idem-1");

        assertEquals(101, result.getOrderDetails().get(0).getCustomizations().get(0).getOptions().get(0).getCustomizationOptionsId().intValue());
    }

    /**
     * A replayed confirmation hands back the order that was already sold, so that one has to
     * carry its choices for the same reason a freshly read one does. Going back to the mapper
     * directly here would quietly return a bare order.
     */
    @Test
    void insertWithIdempotency_whenReplayed_shouldReturnTheExistingOrderWithItsChoices() {
        var existing = orderWithDetails(99, 900);
        var newOrder = new Order().setOrderDetails(List.of(new OrderDetail().setId(1)));
        when(orderMapper.selectByIdempotencyKey("idem-1")).thenReturn(existing);
        when(orderDetailCustomizationService.getByOrderDetailIds(List.of(900)))
                .thenReturn(List.of(customizationOn(900, 101)));

        Order result = orderService.insertWithIdempotency(newOrder, "idem-1");

        assertEquals(99, result.getId().intValue());
        assertEquals(1, result.getOrderDetails().get(0).getCustomizations().size());
    }
}
