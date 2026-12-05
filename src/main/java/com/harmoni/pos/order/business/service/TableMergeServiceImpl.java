package com.harmoni.pos.order.business.service;

import com.harmoni.pos.order.business.service.menu.UserService;
import com.harmoni.pos.order.exception.BusinessBadRequestException;
import com.harmoni.pos.order.mapper.TableMergeMapper;
import com.harmoni.pos.order.model.Order;
import com.harmoni.pos.order.model.OrderStatus;
import com.harmoni.pos.order.model.TableMergeEvent;
import com.harmoni.pos.order.model.TableMergeGroup;
import com.harmoni.pos.order.model.TableMergeLink;
import com.harmoni.pos.order.model.dto.UserDto;
import com.harmoni.pos.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RequiredArgsConstructor
@Service("tableMergeService")
public class TableMergeServiceImpl implements TableMergeService {

    private static final int MAX_MERGE_DEPTH = 32;

    private final TableMergeMapper tableMergeMapper;
    private final OrderService orderService;
    private final UserService userService;

    @Override
    public TableMergeGroup resolveGroup(Integer storeId, String tableNumber) {
        String master = resolveMaster(storeId, tableNumber);
        List<String> members = tableMergeMapper.selectByMaster(storeId, master)
                .stream()
                .map(TableMergeLink::getMemberTableNumber)
                .distinct()
                .sorted()
                .toList();
        List<String> tables = new ArrayList<>();
        tables.add(master);
        tables.addAll(members);
        return new TableMergeGroup()
                .setMasterTableNumber(master)
                .setMemberTableNumbers(members)
                .setTableNumbers(tables);
    }

    @Override
    @Transactional(transactionManager = "transactionSQLTransactionManager")
    public TableMergeGroup merge(String username, String sourceTableNumber, String targetTableNumber) {
        if (sourceTableNumber == null || targetTableNumber == null
                || sourceTableNumber.isBlank() || targetTableNumber.isBlank()) {
            throw new BusinessBadRequestException("Source and target tables are required", null);
        }
        if (sourceTableNumber.equals(targetTableNumber)) {
            throw new BusinessBadRequestException("Source and target tables must differ", null);
        }

        UserDto userDto = userService.getUserDetail(username);
        Integer storeId = userDto.getStore().getId();
        Timestamp[] range = dailyRange(userDto);

        TableMergeGroup sourceGroup = resolveGroup(storeId, sourceTableNumber);
        TableMergeGroup targetGroup = resolveGroup(storeId, targetTableNumber);
        if (sourceGroup.getMasterTableNumber().equals(targetGroup.getMasterTableNumber())) {
            throw new BusinessBadRequestException("Tables are already merged", null);
        }

        requireOpenOrders(storeId, sourceGroup, range);

        String oldMaster = sourceGroup.getMasterTableNumber();
        String newMaster = targetGroup.getMasterTableNumber();
        Date now = new Date(System.currentTimeMillis());

        List<TableMergeLink> movedMembers = new ArrayList<>(
                tableMergeMapper.selectByMaster(storeId, oldMaster));

        tableMergeMapper.reparentMembers(storeId, oldMaster, newMaster);
        tableMergeMapper.deleteByMember(storeId, oldMaster);
        tableMergeMapper.insertLink(new TableMergeLink()
                .setStoreId(storeId)
                .setMasterTableNumber(newMaster)
                .setMemberTableNumber(oldMaster)
                .setCreatedBy(username)
                .setCreatedAt(now));

        audit(storeId, TableMergeEvent.ACTION_MERGE, newMaster, oldMaster, username, now);
        for (TableMergeLink member : movedMembers) {
            audit(storeId, TableMergeEvent.ACTION_MERGE, newMaster,
                    member.getMemberTableNumber(), username, now);
        }

        return resolveGroup(storeId, newMaster);
    }

    @Override
    @Transactional(transactionManager = "transactionSQLTransactionManager")
    public TableMergeGroup unmerge(String username, String tableNumber) {
        if (tableNumber == null || tableNumber.isBlank()) {
            throw new BusinessBadRequestException("Table number is required", null);
        }
        UserDto userDto = userService.getUserDetail(username);
        Integer storeId = userDto.getStore().getId();
        TableMergeGroup group = resolveGroup(storeId, tableNumber);
        String master = group.getMasterTableNumber();
        Date now = new Date(System.currentTimeMillis());

        if (tableNumber.equals(master)) {
            for (String member : group.getMemberTableNumbers()) {
                audit(storeId, TableMergeEvent.ACTION_UNMERGE, master, member, username, now);
            }
            tableMergeMapper.deleteByMaster(storeId, master);
        } else {
            audit(storeId, TableMergeEvent.ACTION_UNMERGE, master, tableNumber, username, now);
            tableMergeMapper.deleteByMember(storeId, tableNumber);
        }

        return resolveGroup(storeId, tableNumber);
    }

    @Override
    public List<TableMergeGroup> listGroups(String username) {
        UserDto userDto = userService.getUserDetail(username);
        Integer storeId = userDto.getStore().getId();
        Map<String, List<String>> byMaster = new LinkedHashMap<>();
        for (TableMergeLink link : tableMergeMapper.selectByStoreId(storeId)) {
            byMaster.computeIfAbsent(link.getMasterTableNumber(), key -> new ArrayList<>())
                    .add(link.getMemberTableNumber());
        }
        List<TableMergeGroup> groups = new ArrayList<>();
        byMaster.forEach((master, members) -> {
            List<String> sorted = members.stream().distinct().sorted().toList();
            List<String> tables = new ArrayList<>();
            tables.add(master);
            tables.addAll(sorted);
            groups.add(new TableMergeGroup()
                    .setMasterTableNumber(master)
                    .setMemberTableNumbers(sorted)
                    .setTableNumbers(tables));
        });
        return groups;
    }

    @Override
    @Transactional(transactionManager = "transactionSQLTransactionManager")
    public boolean releaseIfSettled(Integer storeId, String tableNumber, String username,
                                    Timestamp from, Timestamp until) {
        TableMergeGroup group = resolveGroup(storeId, tableNumber);
        if (group.getMemberTableNumbers().isEmpty()) {
            return false;
        }
        List<Integer> ids = orderService.selectIdsByTableNumbers(
                storeId, group.getTableNumbers(), from, until);
        if (!ids.isEmpty()) {
            boolean anyOpen = orderService.selectByIds(ids).stream()
                    .anyMatch(order -> order.getStatus() != OrderStatus.PAID
                            && order.getStatus() != OrderStatus.VOID);
            if (anyOpen) {
                return false;
            }
        }

        Date now = new Date(System.currentTimeMillis());
        String master = group.getMasterTableNumber();
        for (String member : group.getMemberTableNumbers()) {
            audit(storeId, TableMergeEvent.ACTION_PAID, master, member, username, now);
        }
        tableMergeMapper.deleteByMaster(storeId, master);
        return true;
    }

    private String resolveMaster(Integer storeId, String tableNumber) {
        String current = tableNumber;
        for (int depth = 0; depth < MAX_MERGE_DEPTH; depth++) {
            TableMergeLink link = tableMergeMapper.selectByMember(storeId, current);
            if (link == null) {
                return current;
            }
            current = link.getMasterTableNumber();
        }
        throw new BusinessBadRequestException("Table merge link cycle detected", null);
    }

    /**
     * A merge only needs something to pay on the source. Already-paid orders stay
     * on the bill and are simply skipped by payment, so they must not block a
     * merge of the remaining open orders.
     */
    private void requireOpenOrders(Integer storeId, TableMergeGroup group, Timestamp[] range) {
        List<Integer> ids = orderService.selectIdsByTableNumbers(
                storeId, group.getTableNumbers(), range[0], range[1]);
        if (ids.isEmpty()) {
            throw new BusinessBadRequestException("Source table has no open orders", null);
        }
        List<Order> orders = orderService.selectByIds(ids);
        boolean hasOpen = orders.stream().anyMatch(order ->
                order.getStatus() != OrderStatus.PAID && order.getStatus() != OrderStatus.VOID);
        if (!hasOpen) {
            throw new BusinessBadRequestException("Source table has no open orders", null);
        }
    }

    private Timestamp[] dailyRange(UserDto userDto) {
        return com.harmoni.pos.order.utils.DateTimeUtils.getDailyTimeRange(
                java.time.ZoneId.of(userDto.getStore().getTimeZone()));
    }

    private void audit(Integer storeId, String action, String master, String member,
                       String username, Date at) {
        tableMergeMapper.insertEvent(new TableMergeEvent()
                .setStoreId(storeId)
                .setAction(action)
                .setMasterTableNumber(master)
                .setMemberTableNumber(member)
                .setCreatedBy(username)
                .setCreatedAt(at));
    }
}
