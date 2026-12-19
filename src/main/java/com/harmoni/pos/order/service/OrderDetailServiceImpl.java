package com.harmoni.pos.order.service;

import com.harmoni.pos.order.business.service.menu.MenuService;
import com.harmoni.pos.order.exception.BusinessBadRequestException;
import com.harmoni.pos.order.mapper.OrderDetailMapper;
import com.harmoni.pos.order.model.OrderDetail;
import com.harmoni.pos.order.model.OrderDetailComboSelection;
import com.harmoni.pos.order.model.OrderDetailSku;
import com.harmoni.pos.order.model.OrderDetailCustomization;
import com.harmoni.pos.order.model.OrderDetailCustomizationOption;
import com.harmoni.pos.order.model.dto.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.ObjectUtils;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Implementation of the {@link OrderDetailService} interface.
 * Provides business logic for managing {@link OrderDetail} and related SKU data.
 * <p>
 * This service includes functionality for:
 * - CRUD operations on {@link OrderDetail}
 * - Bulk insert with associated {@link OrderDetailSku}
 * - Populating order details from DTOs using product and SKU services
 * </p>
 *
 * @author Ahmad
 * @since 1.0
 */
@RequiredArgsConstructor
@Service("orderDetailService")
public class OrderDetailServiceImpl implements OrderDetailService {

    private final OrderDetailMapper orderDetailMapper;
    private final MenuService menuService;
    private final OrderDetailSkuService orderDetailSkuService;
    private final OrderDetailCustomizationService orderDetailCustomizationService;
    private final OrderDetailComboSelectionService orderDetailComboSelectionService;

    /**
     * Deletes an order detail by its primary key.
     *
     * @param id the ID of the order detail
     * @return number of rows affected
     */
    @Override
    public int deleteByPrimaryKey(Integer id) {
        return orderDetailMapper.deleteByPrimaryKey(id);
    }

    /**
     * Inserts a single {@link OrderDetail} into the database.
     *
     * @param row the order detail to insert
     * @return number of rows affected
     */
    @Override
    public int insert(OrderDetail row) {
        return orderDetailMapper.insert(row);
    }

    /**
     * Inserts a list of {@link OrderDetail} and their associated SKUs into the database.
     *
     * @param orderDetails list of order details to insert
     */
    @Override
    public void insertBulk(List<OrderDetail> orderDetails) {
        orderDetailMapper.insertBulk(orderDetails);

        List<OrderDetailSku> orderDetailSkus = new ArrayList<>();
        List<OrderDetailCustomization> customizations = new ArrayList<>();
        List<OrderDetailComboSelection> comboSelections = new ArrayList<>();
        Date now = new Date(System.currentTimeMillis());
        for (OrderDetail orderDetail : orderDetails) {
            orderDetail.setCreatedAt(now);
            if (!ObjectUtils.isEmpty(orderDetail.getCustomizations())) {
                for (OrderDetailCustomization customization : orderDetail.getCustomizations()) {
                    customization.setOrderDetailId(orderDetail.getId());
                    customization.setCreatedAt(now);
                    customizations.add(customization);
                }
            }
            if (!ObjectUtils.isEmpty(orderDetail.getComboSelections())) {
                for (OrderDetailComboSelection selection : orderDetail.getComboSelections()) {
                    selection.setOrderDetailId(orderDetail.getId());
                    selection.setCreatedAt(now);
                    comboSelections.add(selection);
                }
            }
            for (OrderDetailSku orderDetailSku : orderDetail.getOrderDetailSkus()) {
                orderDetailSku.setOrderDetailId(orderDetail.getId());
                orderDetailSku.setCreatedAt(now);
                orderDetailSkus.add(orderDetailSku);
            }
        }
        orderDetailSkuService.insertBulk(orderDetailSkus);
        // The SKU lines now have their ids, so each choice can be filed against the line it
        // was made for. This has to happen after the insert — the id it copies is generated
        // by that statement — and before the choices are written.
        for (OrderDetailCustomization customization : customizations) {
            if (customization.getOrderDetailSku() != null) {
                customization.setOrderDetailSkuId(customization.getOrderDetailSku().getId());
            }
        }
        orderDetailCustomizationService.record(customizations);
        for (OrderDetailComboSelection selection : comboSelections) {
            if (selection.getOrderDetailSku() != null) {
                selection.setOrderDetailSkuId(selection.getOrderDetailSku().getId());
            }
        }
        orderDetailComboSelectionService.record(comboSelections);
    }



    /**
     * Retrieves an {@link OrderDetail} by its ID.
     *
     * @param id the ID of the order detail
     * @return the matching order detail or {@code null} if not found
     */
    @Override
    public OrderDetail selectByPrimaryKey(Integer id) {
        return orderDetailMapper.selectByPrimaryKey(id);
    }

    /**
     * Populates a list of {@link OrderDetail} from the provided DTOs, store ID, and username.
     *
     * @param orderDetailDtos the list of order detail DTOs
     * @param storeId         the store ID
     * @param username        the username of the requester
     * @return a list of populated order details
     */
    @Override
    public List<OrderDetail> populateOrderDetail(List<OrderDetailDto> orderDetailDtos, Integer storeId,
                                                 String username) {
        return populateOrderDetail(orderDetailDtos, storeId, username, null, 0, false);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<OrderDetail> populateOrderDetail(List<OrderDetailDto> orderDetailDtos, Integer storeId,
                                                 String username, String orderNo, Integer batchNo,
                                                 boolean reserveStock) {
        if (ObjectUtils.isEmpty(orderDetailDtos)) {
            return new ArrayList<>();
        }

        List<RequestedLine> requested = flatten(orderDetailDtos);
        ValidateOrderItemsRequestDto validationRequest = toValidationRequest(storeId, requested);
        validationRequest.setOrderNo(orderNo);
        validationRequest.setBatchNo(batchNo == null ? 0 : batchNo);
        validationRequest.setReserveStock(reserveStock);
        ValidateOrderItemsResponseDto confirmed = menuService.validateOrderItems(
                validationRequest, username);

        if (confirmed == null || !confirmed.isValid()) {
            // The menu service rejects a bad basket outright rather than answering with a
            // partial list, so an unconfirmed answer means nothing about the basket is
            // trustworthy. Continuing on a best guess would sell lines at prices nobody
            // checked.
            throw new BusinessBadRequestException("exception.validateOrderItems.unavailable", null);
        }

        return assemble(orderDetailDtos, requested, confirmed.getItems());
    }

    /**
     * Flattens the request into one entry per SKU line, which is the shape the menu service
     * validates: it prices a product and SKU pair, and a product may legitimately be ordered
     * as several SKUs on the same line.
     *
     * @param orderDetailDtos the incoming basket
     * @return each SKU line, remembering which {@link OrderDetail} it belongs to
     */
    private static List<RequestedLine> flatten(List<OrderDetailDto> orderDetailDtos) {
        List<RequestedLine> lines = new ArrayList<>();
        for (OrderDetailDto orderDetailDto : orderDetailDtos) {
            if (ObjectUtils.isEmpty(orderDetailDto.getOrderDetailSkus())) {
                continue;
            }
            for (OrderDetailSkuDto skuDto : orderDetailDto.getOrderDetailSkus()) {
                lines.add(new RequestedLine(orderDetailDto, skuDto));
            }
        }
        return lines;
    }

    /**
     * Translates the flattened lines into the menu service's request.
     *
     * @param storeId the store the sale is being made at
     * @param lines   the SKU lines being ordered
     * @return the request, carrying ids, quantities and chosen options and nothing else
     */
    private static ValidateOrderItemsRequestDto toValidationRequest(Integer storeId, List<RequestedLine> lines) {
        ValidateOrderItemsRequestDto request = new ValidateOrderItemsRequestDto();
        request.setStoreId(storeId);
        request.setItems(lines.stream()
                .map(RequestedLine::toRequest)
                .collect(Collectors.toList()));
        return request;
    }

    /**
     * Builds the product level order details from the confirmed SKU lines.
     *
     * @param orderDetailDtos the original request, to copy remarks from
     * @param requested       the flattened lines that were sent to the menu service
     * @param confirmed       the menu service's answer about each line
     * @return one {@link OrderDetail} per product, each holding its confirmed SKU lines
     */
    private static List<OrderDetail> assemble(List<OrderDetailDto> orderDetailDtos, List<RequestedLine> requested,
                                              List<ValidatedOrderItemDto> confirmed) {
        List<ValidatedOrderItemDto> answers = confirmed == null ? List.of() : confirmed;
        if (answers.size() != requested.size()) {
            throw new BusinessBadRequestException("exception.validateOrderItems.unavailable", null);
        }

        List<ConfirmedLine> pairs = new ArrayList<>(requested.size());
        for (int index = 0; index < requested.size(); index++) {
            RequestedLine line = requested.get(index);
            ValidatedOrderItemDto answer = answers.get(index);
            if (!line.matches(answer)) {
                throw new BusinessBadRequestException("exception.validateOrderItems.unavailable", null);
            }
            pairs.add(new ConfirmedLine(line, answer));
        }

        List<OrderDetail> orderDetails = new ArrayList<>(orderDetailDtos.size());
        for (OrderDetailDto orderDetailDto : orderDetailDtos) {
            List<ConfirmedLine> mine = pairs.stream()
                    .filter(pair -> pair.line().orderDetailDto() == orderDetailDto)
                    .collect(Collectors.toList());
            if (mine.isEmpty()) {
                continue;
            }
            orderDetails.add(toOrderDetail(mine));
        }
        return orderDetails;
    }

    /**
     * Builds one product level {@link OrderDetail} from every confirmed SKU line that belongs
     * to it, totalling them.
     * <p>
     * The product's own fields are taken from the first confirmed line, which is the
     * catalogue's answer for that product. All the lines under it were confirmed against the
     * same product, so they agree on it.
     *
     * @param lines the confirmed lines under one product
     * @return the populated product line
     */
    private static OrderDetail toOrderDetail(List<ConfirmedLine> lines) {
        ValidatedOrderItemDto product = lines.getFirst().answer();

        List<OrderDetailSku> skus = new ArrayList<>(lines.size());
        BigDecimal amount = BigDecimal.ZERO;
        for (ConfirmedLine line : lines) {
            OrderDetailSku sku = toOrderDetailSku(line.line(), line.answer());
            skus.add(sku);
            amount = amount.add(sku.getAmount());
        }

        // Each SKU line keeps its own choices. Merging them by customization alone put
        // both variants' Temperature options in one group, so an order with Big (Hot) and
        // Regular (Ice) claimed the product was both hot and iced.
        List<OrderDetailCustomization> customizations = new ArrayList<>();
        for (int index = 0; index < lines.size(); index++) {
            ConfirmedLine line = lines.get(index);
            OrderDetailSku sku = skus.get(index);
            for (OrderDetailCustomization customization : toOrderCustomizations(
                    line.answer().getCustomizations(), line.line().skuDto().getQuantity())) {
                customization.setOrderDetailSku(sku);
                customizations.add(customization);
            }
        }
        List<OrderDetailCustomization> merged = mergeCustomizationsPerSku(customizations);

        List<OrderDetailComboSelection> comboSelections = new ArrayList<>();
        for (int index = 0; index < lines.size(); index++) {
            ConfirmedLine line = lines.get(index);
            OrderDetailSku sku = skus.get(index);
            for (OrderDetailComboSelection selection : toComboSelections(
                    line.answer().getComboSelections())) {
                selection.setOrderDetailSku(sku);
                comboSelections.add(selection);
            }
        }

        BigDecimal surchargeTotal = merged.stream()
                .filter(g -> g.getOptions() != null)
                .flatMap(g -> g.getOptions().stream())
                .map(OrderDetailCustomizationOption::getAmount)
                .filter(java.util.Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new OrderDetail()
                .setProductId(product.getProductId())
                .setProductName(product.getProductName())
                .setCategoryId(product.getCategoryId())
                .setCategoryName(product.getCategoryName())
                .setRemark(lines.getFirst().line().orderDetailDto().getRemark())
                .setOrderDetailSkus(skus)
                .setCustomizations(merged.isEmpty() ? null : merged)
                .setComboSelections(comboSelections.isEmpty() ? null : comboSelections)
                .setAmount(amount.add(surchargeTotal));
    }

    /**
     * Builds one {@link OrderDetailSku} from the line that was asked for and the line the
     * menu service confirmed.
     * <p>
     * The amount stays the gross SKU charge. Any customization surcharge is totalled at
     * the {@link OrderDetail} level, where the customization snapshots are attached.
     *
     * @param line   what was asked for
     * @param answer what the catalogue says about it
     * @return the stored line, priced from the catalogue
     */
    private static OrderDetailSku toOrderDetailSku(RequestedLine line, ValidatedOrderItemDto answer) {
        // The line's name and its price are the catalogue's, not the request's. The product
        // name has always been resolved this way; the SKU name used to be taken from the
        // client and stored, which meant a client could label a line anything and have it
        // printed that way on the receipt.
        // The menu service returns the authoritative unit price on the line, which
        // for a combo includes its component extra charges. Older responses only
        // carried skuPrice, so fall back to it when unitPrice is absent.
        BigDecimal price = zeroIfNull(answer.getUnitPrice() != null
                ? answer.getUnitPrice() : answer.getSkuPrice());
        int quantity = answer.getQuantity() == null ? line.skuDto().getQuantity() : answer.getQuantity();

        OrderDetailSku orderDetailSku = new OrderDetailSku()
                .setSkuId(answer.getSkuId())
                .setSkuName(answer.getSkuName() == null ? "" : answer.getSkuName())
                .setQuantity(quantity)
                .setPrice(price);

        orderDetailSku.setAmount(price.multiply(BigDecimal.valueOf(quantity)));
        return orderDetailSku;
    }

    /**
     * Copies the confirmed choices into the snapshot rows that will be stored against the
     * line, working out what each one charged.
     * <p>
     * The menu service supplies the name and the per unit price but no total, because
     * multiplying is the order service's arithmetic: it knows the quantity on the parent
     * line, and it is the side that applies promotions afterwards. A choice asked for three
     * times on a line of two therefore costs six times the option's price, not three.
     *
     * @param confirmed the confirmed choices, empty when the line had none
     * @param quantity  the number of units on the line the choices belong to
     * @return the snapshot rows
     */
    private static List<OrderDetailCustomization> toOrderCustomizations(List<ValidatedCustomizationDto> confirmed,
                                                                       int quantity) {
        if (ObjectUtils.isEmpty(confirmed)) {
            return new ArrayList<>();
        }
        return confirmed.stream()
                .collect(Collectors.groupingBy(c -> c.getCustomizationId() == null ? -1 : c.getCustomizationId()))
                .entrySet().stream()
                .map(entry -> {
                    List<ValidatedCustomizationDto> choices = entry.getValue();
                    OrderDetailCustomization group = new OrderDetailCustomization()
                            .setCustomizationId(choices.getFirst().getCustomizationId())
                            .setCustomizationName(choices.getFirst().getCustomizationName());
                    List<OrderDetailCustomizationOption> options = choices.stream()
                            .map(choice -> new OrderDetailCustomizationOption()
                                    .setCustomizationOptionsId(choice.getCustomizationOptionId())
                                    .setCustomizationOptionName(choice.getOptionName())
                                    .setPrice(choice.getPrice())
                                    .setQuantity(choice.getQuantity())
                                    .setAmount(zeroIfNull(choice.getPrice())
                                            .multiply(BigDecimal.valueOf(choice.getQuantity() == null ? 1 : choice.getQuantity()))
                                            .multiply(BigDecimal.valueOf(quantity))))
                            .collect(Collectors.toList());
                    group.setOptions(options);
                    return group;
                })
                .collect(Collectors.toList());
    }

    /**
     * Collapses the choices of each SKU line into one group per customization.
     * <p>
     * Grouping is by SKU as well as by customization: a product sold as two variants
     * holds two Temperature groups, one per line, each carrying only what that variant was
     * ordered with. Grouping by customization alone is what lost the association — the
     * options of both variants ended up under a single group with nothing saying which
     * line they belonged to.
     * <p>
     * Order follows the SKU lines, then the customization id, so a receipt lists the first
     * variant's choices before the second's.
     *
     * @param customizations every group built for the product line, each knowing its SKU line
     * @return one group per (SKU line, customization)
     */
    private static List<OrderDetailCustomization> mergeCustomizationsPerSku(
            List<OrderDetailCustomization> customizations) {
        // Matched on object identity, not equals: two SKU lines can be field-identical
        // (same variant ordered twice) and their choices must still stay apart. A linear
        // walk keeps the lines and their customizations in the order they were sent.
        List<OrderDetailCustomization> merged = new ArrayList<>();
        for (OrderDetailCustomization candidate : customizations) {
            OrderDetailCustomization existing = merged.stream()
                    .filter(group -> group.getOrderDetailSku() == candidate.getOrderDetailSku()
                            && Objects.equals(group.getCustomizationId(), candidate.getCustomizationId()))
                    .findFirst()
                    .orElse(null);
            if (existing == null) {
                merged.add(new OrderDetailCustomization()
                        .setCustomizationId(candidate.getCustomizationId())
                        .setCustomizationName(candidate.getCustomizationName())
                        .setOrderDetailSku(candidate.getOrderDetailSku())
                        .setOptions(candidate.getOptions() == null
                                ? new ArrayList<>() : new ArrayList<>(candidate.getOptions())));
            } else if (candidate.getOptions() != null) {
                existing.getOptions().addAll(candidate.getOptions());
            }
        }
        return merged;
    }

    /**
     * Copies the confirmed combo component selections into the snapshot rows stored
     * against the line. The menu service supplies the names and per unit extra charge;
     * the line price already includes them, so no total is computed here.
     *
     * @param confirmed the confirmed combo selections, empty when the line is not a combo
     * @return the snapshot rows
     */
    private static List<OrderDetailComboSelection> toComboSelections(
            List<ValidatedComboSelectionDto> confirmed) {
        if (ObjectUtils.isEmpty(confirmed)) {
            return new ArrayList<>();
        }
        List<OrderDetailComboSelection> rows = new ArrayList<>(confirmed.size());
        for (ValidatedComboSelectionDto selection : confirmed) {
            if (selection == null) {
                continue;
            }
            rows.add(new OrderDetailComboSelection()
                    .setGroupId(selection.getGroupId())
                    .setGroupName(selection.getGroupName())
                    .setComponentProductId(selection.getComponentProductId())
                    .setComponentProductName(selection.getComponentProductName())
                    .setComponentSkuId(selection.getComponentSkuId())
                    .setComponentSkuName(selection.getComponentSkuName())
                    .setQuantity(selection.getQuantity() == null ? 1 : selection.getQuantity())
                    .setExtraCharge(zeroIfNull(selection.getExtraCharge())));
        }
        return rows;
    }

    private static BigDecimal zeroIfNull(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    /**
     * One SKU line of the basket, flattened out of the request and remembering which product
     * line it came from.
     *
     * @param orderDetailDto the product line this belongs to
     * @param skuDto         the SKU line as the client sent it
     */
    private record RequestedLine(OrderDetailDto orderDetailDto, OrderDetailSkuDto skuDto) {

        /**
         * States this line for the menu service: ids, quantity and the chosen options.
         *
         * @return the request entry
         */
        ValidateOrderItemRequestDto toRequest() {
            ValidateOrderItemRequestDto item = new ValidateOrderItemRequestDto();
            item.setProductId(orderDetailDto.getProductId());
            item.setSkuId(skuDto.getSkuId());
            item.setQuantity(skuDto.getQuantity());
            item.setCustomizations(skuDto.getCustomizations() == null
                    ? new ArrayList<>()
                    : skuDto.getCustomizations());
            item.setComboSelections(skuDto.getComboSelections() == null
                    ? new ArrayList<>()
                    : skuDto.getComboSelections());
            return item;
        }

        /**
         * Whether the menu service answered about the line that was actually asked for.
         *
         * @param answer one confirmed line
         * @return true when it names the same product and SKU
         */
        boolean matches(ValidatedOrderItemDto answer) {
            return answer != null
                    && Objects.equals(orderDetailDto.getProductId(), answer.getProductId())
                    && Objects.equals(skuDto.getSkuId(), answer.getSkuId());
        }
    }

    /**
     * A requested line together with the menu service's answer about it.
     *
     * @param line   what was asked for
     * @param answer what the catalogue confirmed
     */
    private record ConfirmedLine(RequestedLine line, ValidatedOrderItemDto answer) {
    }

    /**
     * Updates an existing {@link OrderDetail} record.
     *
     * @param row the updated order detail
     * @return number of rows affected
     */
    @Override
    public int updateByPrimaryKey(OrderDetail row) {
        return orderDetailMapper.updateByPrimaryKey(row);
    }
}
