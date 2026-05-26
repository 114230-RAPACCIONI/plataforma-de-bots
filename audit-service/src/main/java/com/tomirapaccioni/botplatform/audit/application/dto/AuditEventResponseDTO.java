package com.tomirapaccioni.botplatform.audit.application.dto;

import com.tomirapaccioni.botplatform.audit.domain.AuditAction;
import com.tomirapaccioni.botplatform.audit.domain.AuditEvent;
import lombok.Data;

import java.time.Instant;

@Data
public class AuditEventResponseDTO {

    private Long id;
    private Long userId;
    private AuditAction action;
    private String resourceType;
    private String resourceId;
    private String metadata;
    private String ip;
    private Instant createdAt;

    public static AuditEventResponseDTO from(AuditEvent e) {
        AuditEventResponseDTO dto = new AuditEventResponseDTO();
        dto.setId(e.getId());
        dto.setUserId(e.getUserId());
        dto.setAction(e.getAction());
        dto.setResourceType(e.getResourceType());
        dto.setResourceId(e.getResourceId());
        dto.setMetadata(e.getMetadata());
        dto.setIp(e.getIp());
        dto.setCreatedAt(e.getCreatedAt());
        return dto;
    }
}
