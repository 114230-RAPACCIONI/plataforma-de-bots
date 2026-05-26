package com.tomirapaccioni.botplatform.identity.application.dto.admin;

import com.tomirapaccioni.botplatform.identity.domain.Organization;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/** Resumen de organización para listado admin. */
@Data
@Builder
public class AdminOrganizationSummaryDTO {

    private Long id;
    private String name;
    private String slug;
    private Long ownerId;
    private LocalDateTime createdAt;

    public static AdminOrganizationSummaryDTO from(Organization org) {
        return AdminOrganizationSummaryDTO.builder()
                .id(org.getId())
                .name(org.getName())
                .slug(org.getSlug())
                .ownerId(org.getOwnerId())
                .createdAt(org.getCreatedAt())
                .build();
    }
}
