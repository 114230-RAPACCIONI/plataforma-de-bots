package com.tomirapaccioni.botplatform.audit.controller;

import com.tomirapaccioni.botplatform.audit.application.dto.AuditEventRequestDTO;
import com.tomirapaccioni.botplatform.audit.application.service.AuditService;
import com.tomirapaccioni.botplatform.audit.config.InternalKeyValidator;
import com.tomirapaccioni.botplatform.audit.infrastructure.security.JwtValidator;
import com.tomirapaccioni.botplatform.audit.domain.AuditAction;
import com.tomirapaccioni.botplatform.audit.domain.AuditEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = InternalAuditController.class)
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
@DisplayName("InternalAuditController")
class InternalAuditControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuditService auditService;
    @MockitoBean
    private InternalKeyValidator internalKeyValidator;
    @MockitoBean
    private JwtValidator jwtValidator;

    private static final String VALID_PAYLOAD = """
            {"userId":1,"action":"create_bot","resourceType":"bot","resourceId":"bot-123"}
            """;

    @Test
    @DisplayName("POST /api/internal/audit/events - clave inválida -> 401")
    void recordEvent_invalidKey_returns401() throws Exception {
        // Given
        when(internalKeyValidator.isValid("wrong-key")).thenReturn(false);

        // When / Then
        mockMvc.perform(post("/api/internal/audit/events")
                        .header("X-Internal-Key", "wrong-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_PAYLOAD))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Invalid or missing X-Internal-Key"));
    }

    @Test
    @DisplayName("POST /api/internal/audit/events - sin clave cuando se requiere -> 401")
    void recordEvent_missingKeyWhenRequired_returns401() throws Exception {
        // Given
        when(internalKeyValidator.isValid(null)).thenReturn(false);

        // When / Then
        mockMvc.perform(post("/api/internal/audit/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_PAYLOAD))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("POST /api/internal/audit/events - clave válida -> 201")
    void recordEvent_validKey_returns201() throws Exception {
        // Given
        when(internalKeyValidator.isValid("test-internal-key")).thenReturn(true);
        AuditEvent event = AuditEvent.builder().id(1L).userId(1L).action(AuditAction.create_bot).build();
        when(auditService.record(any(AuditEventRequestDTO.class))).thenReturn(event);

        // When / Then
        mockMvc.perform(post("/api/internal/audit/events")
                        .header("X-Internal-Key", "test-internal-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_PAYLOAD))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1));
    }

    @Test
    @DisplayName("POST /api/internal/audit/events - service lanza excepción -> 400")
    void recordEvent_serviceThrows_returns400() throws Exception {
        // Given
        when(internalKeyValidator.isValid("test-internal-key")).thenReturn(true);
        when(auditService.record(any(AuditEventRequestDTO.class)))
                .thenThrow(new IllegalArgumentException("Invalid action"));

        // When / Then
        mockMvc.perform(post("/api/internal/audit/events")
                        .header("X-Internal-Key", "test-internal-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_PAYLOAD))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Invalid action"));
    }

    @Test
    @DisplayName("POST /api/internal/audit/events - payload inválido (sin userId) -> 400")
    void recordEvent_invalidPayload_returns400() throws Exception {
        // Given
        when(internalKeyValidator.isValid("test-internal-key")).thenReturn(true);
        when(auditService.record(any(AuditEventRequestDTO.class)))
                .thenThrow(new IllegalArgumentException("userId is required"));

        // When / Then
        mockMvc.perform(post("/api/internal/audit/events")
                        .header("X-Internal-Key", "test-internal-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"create_bot\"}"))
                .andExpect(status().isBadRequest());
    }
}
