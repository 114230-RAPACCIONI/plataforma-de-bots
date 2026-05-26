package com.tomirapaccioni.botplatform.audit;

import com.tomirapaccioni.botplatform.audit.application.dto.AuditEventRequestDTO;
import com.tomirapaccioni.botplatform.audit.application.dto.AuditEventResponseDTO;
import com.tomirapaccioni.botplatform.audit.application.service.AuditService;
import com.tomirapaccioni.botplatform.audit.domain.AuditAction;
import com.tomirapaccioni.botplatform.audit.domain.AuditEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
@DisplayName("Integración Audit Service")
class AuditIntegrationTest {

    @Autowired
    private AuditService auditService;

    @Test
    @DisplayName("record + findByUserId - flujo completo")
    void recordAndFindByUserId_fullFlow() {
        // Given
        AuditEventRequestDTO dto = new AuditEventRequestDTO();
        dto.setUserId(100L);
        dto.setAction(AuditAction.login);
        dto.setResourceType("session");
        dto.setResourceId("sess-1");
        dto.setMetadata("{\"ip\":\"1.2.3.4\"}");
        dto.setIp("192.168.1.1");

        // When
        AuditEvent recorded = auditService.record(dto);
        Page<AuditEventResponseDTO> page = auditService.findByUserId(100L, null, null, 0, 10);

        // Then
        assertThat(recorded.getId()).isNotNull();
        assertThat(recorded.getUserId()).isEqualTo(100L);
        assertThat(page.getContent()).hasSize(1);
        assertThat(page.getContent().get(0).getAction()).isEqualTo(AuditAction.login);
    }

    @Test
    @DisplayName("exportAudit - CSV con datos reales")
    void exportAudit_csvWithData() {
        // Given
        AuditEventRequestDTO dto = new AuditEventRequestDTO();
        dto.setUserId(200L);
        dto.setAction(AuditAction.create_bot);
        dto.setResourceType("bot");
        dto.setResourceId("bot-456");
        auditService.record(dto);

        // When
        var result = auditService.exportAudit(200L, null, null, "csv");

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getContent()).isNotEmpty();
        assertThat(result.getFilename()).endsWith(".csv");
        assertThat(new String(result.getContent())).contains("create_bot");
    }

    @Test
    @DisplayName("findByUserId - con rango de fechas")
    void findByUserId_withDateRange() {
        // Given
        AuditEventRequestDTO dto = new AuditEventRequestDTO();
        dto.setUserId(300L);
        dto.setAction(AuditAction.update_bot);
        auditService.record(dto);

        Instant from = Instant.now().minusSeconds(3600);
        Instant to = Instant.now().plusSeconds(3600);

        // When
        Page<AuditEventResponseDTO> page = auditService.findByUserId(300L, from, to, 0, 10);

        // Then
        assertThat(page.getContent()).hasSize(1);
        assertThat(page.getContent().get(0).getAction()).isEqualTo(AuditAction.update_bot);
    }

    @Test
    @DisplayName("findForExport - limitado a MAX_EXPORT_ROWS")
    void findForExport_respectsLimit() {
        List<AuditEventResponseDTO> result = auditService.findForExport(999L, null, null);
        assertThat(result).isNotNull();
        assertThat(result.size()).isLessThanOrEqualTo(AuditService.MAX_EXPORT_ROWS);
    }
}
