package com.tomirapaccioni.botplatform.notification.application.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class WelcomeRequest {
    @NotBlank
    @Email
    private String to;
    @NotBlank
    private String name;
    private String dashboardUrl;
}
