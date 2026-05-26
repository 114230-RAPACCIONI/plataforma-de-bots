package com.tomirapaccioni.botplatform.subscription.application.dto.admin;

import com.tomirapaccioni.botplatform.contracts.SubscriptionPlan;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AdminTriggerActivationRequestDTO {

    @NotNull(message = "userId is required")
    private Long userId;

    @NotNull(message = "plan is required")
    private SubscriptionPlan plan;

    private String externalPaymentId;
}
