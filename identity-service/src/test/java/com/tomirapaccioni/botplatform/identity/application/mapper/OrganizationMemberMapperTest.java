package com.tomirapaccioni.botplatform.identity.application.mapper;

import com.tomirapaccioni.botplatform.identity.application.dto.OrganizationMemberDTO;
import com.tomirapaccioni.botplatform.identity.domain.OrganizationMember;
import com.tomirapaccioni.botplatform.identity.domain.OrganizationRole;
import com.tomirapaccioni.botplatform.identity.domain.User;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class OrganizationMemberMapperTest {

    private final OrganizationMemberMapper mapper = new OrganizationMemberMapper();

    @Test
    void toDto_withUser_enrichesEmailAndName() {
        OrganizationMember member = OrganizationMember.builder()
                .id(1L)
                .organizationId(10L)
                .userId(100L)
                .role(OrganizationRole.ADMIN)
                .joinedAt(LocalDateTime.now())
                .build();
        User user = User.builder()
                .id(100L)
                .email("test@example.com")
                .name("Test User")
                .build();

        OrganizationMemberDTO dto = mapper.toDto(member, Optional.of(user));

        assertThat(dto.getId()).isEqualTo(1L);
        assertThat(dto.getOrganizationId()).isEqualTo(10L);
        assertThat(dto.getUserId()).isEqualTo(100L);
        assertThat(dto.getRole()).isEqualTo(OrganizationRole.ADMIN);
        assertThat(dto.getUserEmail()).isEqualTo("test@example.com");
        assertThat(dto.getUserName()).isEqualTo("Test User");
    }

    @Test
    void toDto_withoutUser_leavesEmailAndNameNull() {
        OrganizationMember member = OrganizationMember.builder()
                .id(1L)
                .organizationId(10L)
                .userId(100L)
                .role(OrganizationRole.VIEWER)
                .joinedAt(LocalDateTime.now())
                .build();

        OrganizationMemberDTO dto = mapper.toDto(member, Optional.empty());

        assertThat(dto.getId()).isEqualTo(1L);
        assertThat(dto.getUserEmail()).isNull();
        assertThat(dto.getUserName()).isNull();
    }
}
