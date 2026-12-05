package com.harmoni.pos.order.http.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.harmoni.pos.order.business.service.TableMergeService;
import com.harmoni.pos.order.model.TableMergeGroup;
import com.harmoni.pos.order.model.dto.TableMergeDto;
import com.harmoni.pos.order.model.dto.TableUnmergeDto;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TableMergeController.class)
@AutoConfigureMockMvc(addFilters = false)
class TableMergeControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private TableMergeService tableMergeService;

    @Test
    void merge_shouldReturnGroup() throws Exception {
        TableMergeDto dto = new TableMergeDto();
        dto.setSourceTableNumber("2");
        dto.setTargetTableNumber("5");
        when(tableMergeService.merge(eq("cashier"), eq("2"), eq("5")))
                .thenReturn(group("5", List.of("2")));

        mockMvc.perform(post("/api/v1/order/table/merge")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Username", "cashier")
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.masterTableNumber").value("5"))
                .andExpect(jsonPath("$.data.memberTableNumbers[0]").value("2"));
    }

    @Test
    void unmerge_shouldReturnGroup() throws Exception {
        TableUnmergeDto dto = new TableUnmergeDto();
        dto.setTableNumber("2");
        when(tableMergeService.unmerge(eq("cashier"), eq("2")))
                .thenReturn(group("2", List.of()));

        mockMvc.perform(post("/api/v1/order/table/unmerge")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Username", "cashier")
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.masterTableNumber").value("2"));
    }

    @Test
    void merges_shouldListGroups() throws Exception {
        when(tableMergeService.listGroups(anyString()))
                .thenReturn(List.of(group("5", List.of("2"))));

        mockMvc.perform(get("/api/v1/order/table/merges")
                        .header("X-Username", "cashier"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].masterTableNumber").value("5"))
                .andExpect(jsonPath("$.data[0].memberTableNumbers[0]").value("2"));
    }

    private TableMergeGroup group(String master, List<String> members) {
        List<String> tables = new java.util.ArrayList<>();
        tables.add(master);
        tables.addAll(members);
        return new TableMergeGroup()
                .setMasterTableNumber(master)
                .setMemberTableNumbers(members)
                .setTableNumbers(tables);
    }
}
