package com.tomirapaccioni.botplatform.identity.application.mapper;

import com.tomirapaccioni.botplatform.identity.application.dto.OrganizationMemberDTO;
import com.tomirapaccioni.botplatform.identity.domain.OrganizationMember;
import com.tomirapaccioni.botplatform.identity.domain.User;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class OrganizationMemberMapper {

    public OrganizationMemberDTO toDto(OrganizationMember member, Optional<User> user) {
        OrganizationMemberDTO dto = new OrganizationMemberDTO();
        dto.setId(member.getId());
        dto.setOrganizationId(member.getOrganizationId());
        dto.setUserId(member.getUserId());
        dto.setRole(member.getRole());
        dto.setJoinedAt(member.getJoinedAt());
        user.ifPresent(u -> {
            dto.setUserEmail(u.getEmail());
            dto.setUserName(u.getName());
        });
        return dto;
    }
}
