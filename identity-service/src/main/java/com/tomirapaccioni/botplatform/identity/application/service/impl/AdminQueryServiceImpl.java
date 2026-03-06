package com.tomirapaccioni.botplatform.identity.application.service.impl;

import com.tomirapaccioni.botplatform.identity.application.dto.admin.*;
import com.tomirapaccioni.botplatform.identity.application.service.AdminQueryService;
import com.tomirapaccioni.botplatform.identity.domain.UserStatus;
import com.tomirapaccioni.botplatform.identity.infrastructure.persistence.OrganizationRepository;
import com.tomirapaccioni.botplatform.identity.infrastructure.persistence.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class AdminQueryServiceImpl implements AdminQueryService {

    private final UserRepository userRepository;
    private final OrganizationRepository organizationRepository;

    @Override
    @Transactional(readOnly = true)
    public Page<AdminUserSummaryDTO> listUsers(Pageable pageable, String emailFilter, UserStatus statusFilter) {
        String email = (emailFilter != null && !emailFilter.isBlank()) ? emailFilter.trim() : null;
        return userRepository.findAllForAdmin(email, statusFilter, pageable)
                .map(AdminUserSummaryDTO::from);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AdminUserDetailDTO> getUserDetail(Long userId) {
        return userRepository.findById(userId)
                .map(AdminUserDetailDTO::from);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AdminOrganizationSummaryDTO> listOrganizations(Pageable pageable) {
        return organizationRepository.findAll(pageable)
                .map(AdminOrganizationSummaryDTO::from);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AdminOrganizationDetailDTO> getOrganizationDetail(Long organizationId) {
        return organizationRepository.findById(organizationId)
                .map(AdminOrganizationDetailDTO::from);
    }
}
