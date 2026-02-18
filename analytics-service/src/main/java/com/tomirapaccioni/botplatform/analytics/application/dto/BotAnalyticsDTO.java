package com.tomirapaccioni.botplatform.analytics.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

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
}
