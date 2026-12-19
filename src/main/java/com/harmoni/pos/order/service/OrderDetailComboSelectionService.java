package com.harmoni.pos.order.service;

import com.harmoni.pos.order.model.OrderDetailComboSelection;

import java.util.List;

public interface OrderDetailComboSelectionService {

    int record(List<OrderDetailComboSelection> rows);

    List<OrderDetailComboSelection> getByOrderDetailIds(List<Integer> orderDetailIds);
}
