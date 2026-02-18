package com.tomirapaccioni.botplatform.analytics.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConversationSummaryDTO {
    private String sessionId;
    private String botId;
    private String userId;
    private int messageCount;
    private LocalDateTime lastActivity;
}
