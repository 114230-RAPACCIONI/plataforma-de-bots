package com.tomirapaccioni.botplatform.analytics.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BotAnalyticsDTO {
    private String botId;
    private String name;
    private String type;
    private boolean active;
    private long messagesThisMonth;
    /** Latencia promedio en ms (null si no hay datos). */
    private Long avgLatencyMs;
    /** Top intents del mes (null si vacío). */
    private List<String> topIntents;
}
