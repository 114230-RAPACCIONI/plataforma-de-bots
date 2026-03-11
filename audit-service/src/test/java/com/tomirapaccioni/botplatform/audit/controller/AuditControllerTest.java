package com.tomirapaccioni.botplatform.audit.controller;

import com.tomirapaccioni.botplatform.audit.application.dto.AuditEventResponseDTO;
import com.tomirapaccioni.botplatform.audit.application.dto.ExportResultDTO;
import com.tomirapaccioni.botplatform.audit.application.service.AuditService;
import com.tomirapaccioni.botplatform.audit.application.service.DateRangeService;
import com.tomirapaccioni.botplatform.audit.config.CurrentUserProvider;
import com.tomirapaccioni.botplatform.audit.exception.GlobalExceptionHandler;
import com.tomirapaccioni.botplatform.audit.infrastructure.security.JwtValidator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = AuditController.class)
@Import(GlobalExceptionHandler.class)
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
@DisplayName("AuditController")
class AuditControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuditService auditService;
    @MockitoBean
    private CurrentUserProvider currentUserProvider;
    @MockitoBean
    private DateRangeService dateRangeService;
    @MockitoBean
    private JwtValidator jwtValidator;

    @Test
    @DisplayName("GET /api/audit - sin usuario -> 401")
    void getAuditEvents_withoutUser_returns401() throws Exception {
        // Given
        when(currentUserProvider.getCurrentUserId()).thenReturn(Optional.empty());

        // When / Then
        mockMvc.perform(get("/api/audit"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("GET /api/audit - con usuario -> 200 y lista")
    void getAuditEvents_withUser_returns200() throws Exception {
        // Given
        when(currentUserProvider.getCurrentUserId()).thenReturn(Optional.of(10L));
        when(dateRangeService.toStartOfDayUtc(any())).thenReturn(null);
        when(dateRangeService.toEndOfDayUtc(any())).thenReturn(null);
        Page<AuditEventResponseDTO> page = new PageImpl<>(List.of());
        when(auditService.findByUserId(eq(10L), isNull(), isNull(), eq(0), eq(50)))
                .thenReturn(page);

        // When / Then
        mockMvc.perform(get("/api/audit"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    @DisplayName("GET /api/audit - con page y size")
    void getAuditEvents_withPagination_usesParams() throws Exception {
        // Given
        when(currentUserProvider.getCurrentUserId()).thenReturn(Optional.of(10L));
        when(dateRangeService.toStartOfDayUtc(any())).thenReturn(null);
        when(dateRangeService.toEndOfDayUtc(any())).thenReturn(null);
        when(auditService.findByUserId(eq(10L), isNull(), isNull(), eq(1), eq(20)))
                .thenReturn(new PageImpl<>(List.of()));

        // When / Then
        mockMvc.perform(get("/api/audit").param("page", "1").param("size", "20"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("GET /api/audit/export - sin usuario -> 401")
    void exportAudit_withoutUser_returns401() throws Exception {
        // Given
        when(currentUserProvider.getCurrentUserId()).thenReturn(Optional.empty());

        // When / Then
        mockMvc.perform(get("/api/audit/export").param("format", "csv"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("GET /api/audit/export - formato inválido -> 400")
    void exportAudit_invalidFormat_returns400() throws Exception {
        // Given
        when(currentUserProvider.getCurrentUserId()).thenReturn(Optional.of(10L));
        when(dateRangeService.toStartOfDayUtc(any())).thenReturn(null);
        when(dateRangeService.toEndOfDayUtc(any())).thenReturn(null);
        when(auditService.exportAudit(eq(10L), isNull(), isNull(), eq("invalid")))
                .thenThrow(new IllegalArgumentException("Formato no válido. Use: csv, pdf o xlsx"));

        // When / Then
        mockMvc.perform(get("/api/audit/export").param("format", "invalid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Formato no válido. Use: csv, pdf o xlsx"));
    }

    @Test
    @DisplayName("GET /api/audit/export - con usuario -> 200 y contenido")
    void exportAudit_withUser_returns200() throws Exception {
        // Given
        when(currentUserProvider.getCurrentUserId()).thenReturn(Optional.of(10L));
        when(dateRangeService.toStartOfDayUtc(any())).thenReturn(null);
        when(dateRangeService.toEndOfDayUtc(any())).thenReturn(null);
        ExportResultDTO result = new ExportResultDTO(
                "id,userId,action\n".getBytes(),
                "text/csv; charset=UTF-8",
                "audit_export.csv"
        );
        when(auditService.exportAudit(eq(10L), isNull(), isNull(), eq("csv")))
                .thenReturn(result);

        // When / Then
        mockMvc.perform(get("/api/audit/export").param("format", "csv"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("audit_export.csv")))
                .andExpect(header().string("Content-Type", org.hamcrest.Matchers.containsString("text/csv")));
    }
}
