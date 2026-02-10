package com.tomirapaccioni.botplatform.runtime.domain.intent;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Intent {
    private String name;
    private String description;
    private Double confidence;
    private IntentEntities entities;
    private Boolean requiresConfirmation;
}
