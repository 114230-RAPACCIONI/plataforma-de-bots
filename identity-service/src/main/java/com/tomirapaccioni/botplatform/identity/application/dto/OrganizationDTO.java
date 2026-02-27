package com.tomirapaccioni.botplatform.identity.application.dto;

import com.tomirapaccioni.botplatform.identity.domain.Organization;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class OrganizationDTO {
    private Long id;
    private String name;
    private String slug;
    private Long ownerId;
    private LocalDateTime createdAt;

    public static OrganizationDTO from(Organization o) {
        if (o == null) return null;
        OrganizationDTO dto = new OrganizationDTO();
        dto.setId(o.getId());
        dto.setName(o.getName());
        dto.setSlug(o.getSlug());
        dto.setOwnerId(o.getOwnerId());
        dto.setCreatedAt(o.getCreatedAt());
        return dto;
    }
}
