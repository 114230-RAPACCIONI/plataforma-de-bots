package com.tomirapaccioni.botplatform.audit.application.dto;

import com.tomirapaccioni.botplatform.audit.domain.AuditAction;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AuditEventRequestDTO {

    @NotNull(message = "userId is required")
    private Long userId;

    @NotNull(message = "action is required")
    private AuditAction action;

    private String resourceType;
    private String resourceId;
    /** Metadatos no sensibles (ej. botName, planFrom, planTo). */
    private String metadata;
    private String ip;
    private String userAgent;
}
