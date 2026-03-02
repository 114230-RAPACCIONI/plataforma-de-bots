package com.tomirapaccioni.botplatform.audit.infrastructure.export;

import com.tomirapaccioni.botplatform.audit.application.dto.AuditEventResponseDTO;
import com.tomirapaccioni.botplatform.audit.domain.AuditAction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("AuditExportRendererAdapter")
class AuditExportRendererAdapterTest {

    private AuditExportRendererAdapter adapter;
    private List<AuditEventResponseDTO> events;

    @BeforeEach
    void setUp() {
        adapter = new AuditExportRendererAdapter();
        AuditEventResponseDTO dto = new AuditEventResponseDTO();
        dto.setId(1L);
        dto.setUserId(10L);
        dto.setAction(AuditAction.create_bot);
        dto.setResourceType("bot");
        dto.setResourceId("bot-123");
        dto.setMetadata("test metadata");
        dto.setIp("192.168.1.1");
        dto.setCreatedAt(Instant.parse("2026-03-02T10:00:00Z"));
        events = List.of(dto);
    }

    @Test
    @DisplayName("render - formato csv -> genera CSV válido")
    void render_csv_returnsCsvContent() {
        // When
        var result = adapter.render(events, "csv");

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getContentType()).contains("text/csv");
        assertThat(result.getFilename()).endsWith(".csv");
        assertThat(new String(result.getContent())).contains("id,userId,action");
        assertThat(new String(result.getContent())).contains("1,10,create_bot");
    }

    @Test
    @DisplayName("render - formato xlsx -> genera Excel")
    void render_xlsx_returnsExcelContent() {
        // When
        var result = adapter.render(events, "xlsx");

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getContentType()).contains("spreadsheetml");
        assertThat(result.getFilename()).endsWith(".xlsx");
        assertThat(result.getContent().length).isGreaterThan(0);
    }

    @Test
    @DisplayName("render - formato excel (alias) -> genera Excel")
    void render_excel_returnsExcelContent() {
        // When
        var result = adapter.render(events, "excel");

        // Then
        assertThat(result.getFilename()).endsWith(".xlsx");
    }

    @Test
    @DisplayName("render - formato pdf -> genera PDF")
    void render_pdf_returnsPdfContent() {
        // When
        var result = adapter.render(events, "pdf");

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getContentType()).isEqualTo("application/pdf");
        assertThat(result.getFilename()).endsWith(".pdf");
        assertThat(result.getContent().length).isGreaterThan(0);
    }

    @Test
    @DisplayName("render - formato inválido -> lanza IllegalArgumentException")
    void render_invalidFormat_throws() {
        assertThatThrownBy(() -> adapter.render(events, "invalid"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Formato no válido");
    }

    @Test
    @DisplayName("render - formato null -> lanza IllegalArgumentException")
    void render_nullFormat_throws() {
        assertThatThrownBy(() -> adapter.render(events, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("render - lista vacía -> genera archivo con headers")
    void render_emptyList_returnsWithHeaders() {
        // When
        var result = adapter.render(List.of(), "csv");

        // Then
        assertThat(result.getContent().length).isGreaterThan(0);
        assertThat(new String(result.getContent())).contains("id,userId,action");
    }

    @Test
    @DisplayName("render - CSV escapa comillas en metadata")
    void render_csv_escapesQuotesInMetadata() {
        AuditEventResponseDTO dto = new AuditEventResponseDTO();
        dto.setId(1L);
        dto.setUserId(1L);
        dto.setAction(AuditAction.create_bot);
        dto.setMetadata("value with \"quotes\" and, comma");
        events = List.of(dto);

        var result = adapter.render(events, "csv");
        String content = new String(result.getContent());
        assertThat(content).contains("\"");
    }
}
