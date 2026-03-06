package com.tomirapaccioni.botplatform.identity.application.service;

import com.tomirapaccioni.botplatform.identity.application.dto.admin.*;
import com.tomirapaccioni.botplatform.identity.domain.UserStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Optional;

/**
 * Consultas de solo lectura para el panel de super admin.
 * Usado por admin-service vía endpoints internos (X-Internal-Key).
 */
public interface AdminQueryService {

    Page<AdminUserSummaryDTO> listUsers(Pageable pageable, String emailFilter, UserStatus statusFilter);

    Optional<AdminUserDetailDTO> getUserDetail(Long userId);

    Page<AdminOrganizationSummaryDTO> listOrganizations(Pageable pageable);

    Optional<AdminOrganizationDetailDTO> getOrganizationDetail(Long organizationId);
}
