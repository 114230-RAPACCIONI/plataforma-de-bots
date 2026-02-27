package com.tomirapaccioni.botplatform.audit.application.port;

import com.tomirapaccioni.botplatform.audit.application.dto.AuditEventResponseDTO;
import com.tomirapaccioni.botplatform.audit.application.dto.ExportResultDTO;

import java.util.List;

/**
 * Puerto de salida para generar exportaciones de auditoría (CSV, PDF, Excel).
 * La implementación técnica (PDFBox, POI, etc.) vive en infrastructure.
 */
public interface AuditExportRenderer {

    /**
     * Genera el archivo de exportación en el formato indicado.
     *
     * @param events lista de eventos a exportar (no null)
     * @param format "csv", "pdf" o "xlsx"
     * @return contenido, contentType y nombre de archivo
     * @throws IllegalArgumentException si format no es soportado
     */
    ExportResultDTO render(List<AuditEventResponseDTO> events, String format);
}
