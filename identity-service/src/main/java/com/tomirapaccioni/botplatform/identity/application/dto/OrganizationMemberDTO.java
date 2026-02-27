package com.tomirapaccioni.botplatform.identity.application.dto;

import com.tomirapaccioni.botplatform.identity.domain.OrganizationRole;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class OrganizationMemberDTO {
    private Long id;
    private Long organizationId;
    private Long userId;
    private String userEmail;
    private String userName;
    private OrganizationRole role;
    private LocalDateTime joinedAt;
}
