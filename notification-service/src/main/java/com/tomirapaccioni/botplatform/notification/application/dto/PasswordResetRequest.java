package com.tomirapaccioni.botplatform.notification.application.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class PasswordResetRequest {
    @NotBlank
    @Email
    private String to;
    @NotBlank
    private String name;
    @NotBlank
    private String resetUrl;
}
