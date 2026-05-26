package com.tomirapaccioni.botplatform.identity.application.service.impl;

import com.tomirapaccioni.botplatform.identity.application.service.AdminCommandService;
import com.tomirapaccioni.botplatform.identity.application.service.UserService;
import com.tomirapaccioni.botplatform.identity.domain.UserStatus;
import com.tomirapaccioni.botplatform.identity.infrastructure.integration.AuditClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdminCommandServiceImpl implements AdminCommandService {

    private final UserService userService;
    private final AuditClient auditClient;

    @Override
    @Transactional
    public void setUserStatus(Long adminUserId, Long targetUserId, UserStatus status) {
        userService.setUserStatus(targetUserId, status);
        auditClient.record(adminUserId, "admin_user_status_changed", "user", String.valueOf(targetUserId), "status=" + status.name());
    }

    @Override
    @Transactional
    public void verifyEmailByAdmin(Long adminUserId, Long targetUserId) {
        userService.setEmailVerified(targetUserId);
        auditClient.record(adminUserId, "admin_email_verified", "user", String.valueOf(targetUserId), null);
    }

    @Override
    @Transactional
    public void setPasswordByAdmin(Long adminUserId, Long targetUserId, String newPassword) {
        userService.updatePassword(targetUserId, newPassword);
        auditClient.record(adminUserId, "admin_password_reset", "user", String.valueOf(targetUserId), null);
    }
}
