package com.tomirapaccioni.botplatform.notification.application.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class SubscriptionActivatedRequest {
    @NotBlank
    @Email
    @Size(max = 255)
    private String to;
    @NotBlank
    @Size(max = 200)
    private String name;
    @NotBlank
    @Size(max = 100)
    private String plan;
    @Size(max = 2000)
    private String dashboardUrl;
}
