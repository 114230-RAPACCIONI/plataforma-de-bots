package com.tomirapaccioni.botplatform.identity.application.service;

import com.tomirapaccioni.botplatform.identity.application.dto.OrganizationMemberDTO;
import com.tomirapaccioni.botplatform.identity.domain.Organization;
import com.tomirapaccioni.botplatform.identity.domain.OrganizationMember;
import com.tomirapaccioni.botplatform.identity.domain.OrganizationRole;

import java.util.List;
import java.util.Optional;

public interface OrganizationService {

    Organization create(Long ownerUserId, String name, String slug);

    List<Organization> findByUserId(Long userId);

    Optional<Organization> findById(Long id);

    Optional<OrganizationMember> getMembership(Long organizationId, Long userId);

    boolean hasRoleAtLeast(Long organizationId, Long userId, OrganizationRole minRole);

    List<OrganizationMember> getMembers(Long organizationId);

    /**
     * Lista miembros con datos de usuario (email, name) enriquecidos.
     */
    List<OrganizationMemberDTO> getMemberDTOs(Long organizationId);

    OrganizationMember addMember(Long organizationId, Long invitedByUserId, String emailOrUserId, OrganizationRole role);

    /**
     * Añade miembro y retorna DTO enriquecido con datos de usuario.
     */
    OrganizationMemberDTO addMemberAndReturnDTO(Long organizationId, Long invitedByUserId, String emailOrUserId, OrganizationRole role);

    void removeMember(Long organizationId, Long removedByUserId, Long targetUserId);

    Optional<Organization> findByIdAndMember(Long organizationId, Long userId, OrganizationRole minRole);
}
