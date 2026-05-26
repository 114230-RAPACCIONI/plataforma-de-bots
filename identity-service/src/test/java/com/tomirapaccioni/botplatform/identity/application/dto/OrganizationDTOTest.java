package com.tomirapaccioni.botplatform.identity.application.dto;

import com.tomirapaccioni.botplatform.identity.domain.Organization;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class OrganizationDTOTest {

    @Test
    void from_whenOrgNull_returnsNull() {
        assertThat(OrganizationDTO.from(null)).isNull();
    }

    @Test
    void from_whenOrgValid_returnsDTO() {
        LocalDateTime now = LocalDateTime.now();
        Organization org = Organization.builder()
                .id(1L)
                .name("Org")
                .slug("org")
                .ownerId(10L)
                .createdAt(now)
                .build();

        OrganizationDTO dto = OrganizationDTO.from(org);

        assertThat(dto.getId()).isEqualTo(1L);
        assertThat(dto.getName()).isEqualTo("Org");
        assertThat(dto.getSlug()).isEqualTo("org");
        assertThat(dto.getOwnerId()).isEqualTo(10L);
        assertThat(dto.getCreatedAt()).isEqualTo(now);
    }
}
