package com.tomirapaccioni.botplatform.identity.application.dto.admin;

import com.tomirapaccioni.botplatform.identity.domain.User;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/** Detalle de usuario para panel admin (sin password ni token). */
@Data
@Builder
public class AdminUserDetailDTO {

    private Long id;
    private String email;
    private String name;
    private String company;
    private String phone;
    private String status;
    private boolean superAdmin;
    private boolean emailVerified;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime lastLoginAt;

    public static AdminUserDetailDTO from(User user) {
        return AdminUserDetailDTO.builder()
                .id(user.getId())
                .email(user.getEmail())
                .name(user.getName())
                .company(user.getCompany())
                .phone(user.getPhone())
                .status(user.getStatus() != null ? user.getStatus().name() : null)
                .superAdmin(user.isSuperAdmin())
                .emailVerified(user.isEmailVerified())
                .createdAt(user.getCreatedAt())
                .updatedAt(user.getUpdatedAt())
                .lastLoginAt(user.getLastLoginAt())
                .build();
    }
}
