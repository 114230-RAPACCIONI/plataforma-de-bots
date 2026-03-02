package com.tomirapaccioni.botplatform.subscription.application.dto;

import lombok.Builder;
import lombok.Value;

import java.util.List;
import java.util.Map;

/**
 * Resumen de uso del usuario: mensajes, bots, límites y desglose.
 */
@Value
@Builder
public class UsageSummary {

    int currentCount;
    int botCount;
    double usagePercentage;
    int messageLimit;
    int botLimit;
    String plan;
    List<Map<String, Object>> byBot;
    List<Map<String, Object>> byApiKey;
}
