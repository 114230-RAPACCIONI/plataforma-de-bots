package com.tomirapaccioni.botplatform.subscription.application.dto.admin;

import com.tomirapaccioni.botplatform.contracts.SubscriptionPlan;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AdminChangePlanRequestDTO {

    @NotNull(message = "plan is required")
    private SubscriptionPlan plan;
}
