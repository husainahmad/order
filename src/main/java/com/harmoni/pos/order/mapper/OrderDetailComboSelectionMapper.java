package com.harmoni.pos.order.mapper;

import com.harmoni.pos.order.model.OrderDetailComboSelection;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface OrderDetailComboSelectionMapper {

    int insertBulk(List<OrderDetailComboSelection> rows);

    List<OrderDetailComboSelection> selectByOrderDetailIds(List<Integer> orderDetailIds);
}
