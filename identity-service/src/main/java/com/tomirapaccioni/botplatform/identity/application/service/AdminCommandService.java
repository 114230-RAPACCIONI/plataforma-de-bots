package com.tomirapaccioni.botplatform.identity.application.service;

import com.tomirapaccioni.botplatform.identity.domain.UserStatus;

/**
 * Acciones de escritura del panel super admin sobre usuarios.
 * Todas registran auditoría con el adminUserId como actor.
 */
public interface AdminCommandService {

    void setUserStatus(Long adminUserId, Long targetUserId, UserStatus status);

    void verifyEmailByAdmin(Long adminUserId, Long targetUserId);

    void setPasswordByAdmin(Long adminUserId, Long targetUserId, String newPassword);
}
