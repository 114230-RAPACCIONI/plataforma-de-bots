package com.tomirapaccioni.botplatform.notification.application.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class MessageLimitRequest {
    @NotBlank
    @Email
    private String to;
    @NotBlank
    private String name;
    @NotNull
    private Integer currentCount;
    @NotNull
    private Integer limit;
    @NotNull
    private Double usagePercentage;
    private String dashboardUrl;
}
