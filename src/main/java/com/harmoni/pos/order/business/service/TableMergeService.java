package com.harmoni.pos.order.business.service;

import com.harmoni.pos.order.model.TableMergeGroup;

import java.sql.Timestamp;
import java.util.List;

/**
 * Linked table merge: child bills stay on their original tables and are paid
 * through a master table until the group is settled.
 */
public interface TableMergeService {

    /**
     * Resolves the merge group a table belongs to (the table itself when it is
     * not merged).
     */
    TableMergeGroup resolveGroup(Integer storeId, String tableNumber);

    /**
     * Links the source table (and its group, if any) into the target master.
     */
    TableMergeGroup merge(String username, String sourceTableNumber, String targetTableNumber);

    /**
     * Detaches a member from its master; passing the master dissolves the group.
     */
    TableMergeGroup unmerge(String username, String tableNumber);

    /**
     * Lists the active merge groups for the operator's store.
     */
    List<TableMergeGroup> listGroups(String username);

    /**
     * Deletes the group links once every order in the group is paid/void.
     *
     * @return {@code true} when the group was released
     */
    boolean releaseIfSettled(Integer storeId, String tableNumber, String username,
                             Timestamp from, Timestamp until);
}
