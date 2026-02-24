package com.tomirapaccioni.botplatform.notification.application.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class MessageLimitRequest {
    @NotBlank
    @Email
    @Size(max = 255)
    private String to;
    @NotBlank
    @Size(max = 200)
    private String name;
    @NotNull
    private Integer currentCount;
    @NotNull
    private Integer limit;
    @NotNull
    private Double usagePercentage;
    @Size(max = 2000)
    private String dashboardUrl;
}
