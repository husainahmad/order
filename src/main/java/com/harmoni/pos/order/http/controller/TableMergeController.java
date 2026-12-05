package com.harmoni.pos.order.http.controller;

import com.harmoni.pos.order.business.service.TableMergeService;
import com.harmoni.pos.order.http.response.RestAPIResponse;
import com.harmoni.pos.order.model.TableMergeGroup;
import com.harmoni.pos.order.model.dto.TableMergeDto;
import com.harmoni.pos.order.model.dto.TableMergeGroupDto;
import com.harmoni.pos.order.model.dto.TableUnmergeDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST controller for linking/unlinking tables so their bills are paid through
 * one master table.
 */
@RequiredArgsConstructor
@RestController
@Slf4j
@RequestMapping("/api/v1/order/table")
public class TableMergeController {

    private final TableMergeService tableMergeService;

    /**
     * Merges the source table (and its group, if any) into the target master.
     */
    @PostMapping("/merge")
    @PreAuthorize("hasAnyAuthority('order:view', 'terminal:view', 'availability:view', 'rbac:manage')")
    public ResponseEntity<RestAPIResponse> merge(@Valid @RequestBody TableMergeDto mergeDto,
                                                 @RequestHeader("X-Username") String username) {
        TableMergeGroup group = tableMergeService.merge(
                username, mergeDto.getSourceTableNumber(), mergeDto.getTargetTableNumber());
        RestAPIResponse response = RestAPIResponse.builder()
                .data(TableMergeGroupDto.from(group))
                .httpStatus(HttpStatus.CREATED.value())
                .build();
        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    /**
     * Detaches a member from its master; passing the master dissolves the group.
     */
    @PostMapping("/unmerge")
    @PreAuthorize("hasAnyAuthority('order:view', 'terminal:view', 'availability:view', 'rbac:manage')")
    public ResponseEntity<RestAPIResponse> unmerge(@Valid @RequestBody TableUnmergeDto unmergeDto,
                                                   @RequestHeader("X-Username") String username) {
        TableMergeGroup group = tableMergeService.unmerge(username, unmergeDto.getTableNumber());
        RestAPIResponse response = RestAPIResponse.builder()
                .data(TableMergeGroupDto.from(group))
                .httpStatus(HttpStatus.OK.value())
                .build();
        return new ResponseEntity<>(response, HttpStatus.OK);
    }

    /**
     * Lists the active merge groups for the operator's store.
     */
    @GetMapping("/merges")
    @PreAuthorize("hasAnyAuthority('order:view', 'terminal:view', 'availability:view', 'rbac:manage')")
    public ResponseEntity<RestAPIResponse> merges(@RequestHeader("X-Username") String username) {
        List<TableMergeGroupDto> groups = tableMergeService.listGroups(username).stream()
                .map(TableMergeGroupDto::from)
                .toList();
        RestAPIResponse response = RestAPIResponse.builder()
                .data(groups)
                .httpStatus(HttpStatus.OK.value())
                .build();
        return new ResponseEntity<>(response, HttpStatus.OK);
    }
}
