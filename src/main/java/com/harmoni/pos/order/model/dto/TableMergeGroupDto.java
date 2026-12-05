package com.harmoni.pos.order.model.dto;

import com.harmoni.pos.order.model.TableMergeGroup;
import lombok.Data;
import lombok.experimental.Accessors;

import java.util.List;

/**
 * Wire representation of a table merge group.
 */
@Data
@Accessors(chain = true)
public class TableMergeGroupDto {

    private String masterTableNumber;
    private List<String> memberTableNumbers;

    public static TableMergeGroupDto from(TableMergeGroup group) {
        return new TableMergeGroupDto()
                .setMasterTableNumber(group.getMasterTableNumber())
                .setMemberTableNumbers(group.getMemberTableNumbers());
    }
}
