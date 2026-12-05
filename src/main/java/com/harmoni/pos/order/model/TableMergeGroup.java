package com.harmoni.pos.order.model;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.ArrayList;
import java.util.List;

/**
 * A resolved merge group: one master table and its linked child tables.
 */
@Data
@Accessors(chain = true)
public class TableMergeGroup {

    private String masterTableNumber;

    /** Child tables linked to the master; never contains the master itself. */
    private List<String> memberTableNumbers = new ArrayList<>();

    /** The master plus all members, ready for a table-number IN query. */
    private List<String> tableNumbers = new ArrayList<>();
}
