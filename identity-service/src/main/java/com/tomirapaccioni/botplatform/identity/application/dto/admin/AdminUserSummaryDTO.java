package com.tomirapaccioni.botplatform.identity.application.dto.admin;

import com.tomirapaccioni.botplatform.identity.domain.User;
import com.tomirapaccioni.botplatform.identity.domain.UserStatus;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/** Resumen de usuario para listado admin (sin datos sensibles). */
@Data
@Builder
public class AdminUserSummaryDTO {

    private Long id;
    private String email;
    private String name;
    private String status;
    private boolean superAdmin;
    private LocalDateTime createdAt;
    private LocalDateTime lastLoginAt;

    public static AdminUserSummaryDTO from(User user) {
        return AdminUserSummaryDTO.builder()
                .id(user.getId())
                .email(user.getEmail())
                .name(user.getName())
                .status(user.getStatus() != null ? user.getStatus().name() : null)
                .superAdmin(user.isSuperAdmin())
                .createdAt(user.getCreatedAt())
                .lastLoginAt(user.getLastLoginAt())
                .build();
    }
}
