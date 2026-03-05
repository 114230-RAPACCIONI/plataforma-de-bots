package com.tomirapaccioni.botplatform.automation.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AutomationRuleRequest {

    @NotBlank(message = "name is required")
    private String name;

    @NotBlank(message = "triggerEventType is required")
    private String triggerEventType;

    /** JSON string: optional filters, e.g. {"botId":"b1","channel":"whatsapp"} */
    private String triggerFilters;

    @NotBlank(message = "actions is required (JSON array)")
    private String actions;

    @Builder.Default
    private Boolean active = true;
}
