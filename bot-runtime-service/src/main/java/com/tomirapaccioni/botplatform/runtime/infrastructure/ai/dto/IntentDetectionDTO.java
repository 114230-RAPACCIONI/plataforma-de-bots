package com.tomirapaccioni.botplatform.runtime.infrastructure.ai.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IntentDetectionDTO {
    private String intentName;
    private Double confidence;
    private String description;
    private String entitiesJson;
    private String detectionMethod;
}
