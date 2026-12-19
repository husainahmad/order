package com.harmoni.pos.order.service;

import com.harmoni.pos.order.mapper.OrderDetailComboSelectionMapper;
import com.harmoni.pos.order.model.OrderDetailComboSelection;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.ObjectUtils;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

/**
 * Implementation of {@link OrderDetailComboSelectionService} that handles operations related to
 * order detail combo selections.
 */
@Service("orderDetailComboSelectionService")
@RequiredArgsConstructor
@Slf4j
public class OrderDetailComboSelectionServiceImpl implements OrderDetailComboSelectionService {

    private final OrderDetailComboSelectionMapper comboSelectionMapper;

    /**
     * Records a list of order detail combo selections in the database.
     *
     * @param rows the list of order detail combo selections to be recorded
     * @return the number of records inserted
     */
    @Override
    @Transactional(transactionManager = "transactionSQLTransactionManager")
    public int record(List<OrderDetailComboSelection> rows) {
        if (ObjectUtils.isEmpty(rows)) {
            return 0;
        }
        Date now = new Date(System.currentTimeMillis());
        rows.forEach(row -> {
            row.setCreatedAt(now);
            if (row.getQuantity() == null) {
                row.setQuantity(1);
            }
            if (row.getExtraCharge() == null) {
                row.setExtraCharge(BigDecimal.ZERO);
            }
        });
        int inserted = comboSelectionMapper.insertBulk(rows);
        log.debug("Recorded {} combo selections", rows.size());
        return inserted;
    }

    /**
     * Retrieves a list of order detail combo selections by their associated order detail IDs.
     *
     * @param orderDetailIds the list of order detail IDs to query
     * @return a list of order detail combo selections associated with the provided IDs
     */
    @Override
    public List<OrderDetailComboSelection> getByOrderDetailIds(List<Integer> orderDetailIds) {
        if (ObjectUtils.isEmpty(orderDetailIds)) {
            return List.of();
        }
        return comboSelectionMapper.selectByOrderDetailIds(orderDetailIds);
    }
}
