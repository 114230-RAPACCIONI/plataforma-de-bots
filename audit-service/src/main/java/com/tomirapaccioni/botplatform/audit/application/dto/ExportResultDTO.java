package com.tomirapaccioni.botplatform.audit.application.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Resultado de una exportación (CSV, PDF, Excel).
 * Responsabilidad: capa application (contrato entre servicio de aplicación y adaptador de exportación).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ExportResultDTO {
    private byte[] content;
    private String contentType;
    private String filename;
}
