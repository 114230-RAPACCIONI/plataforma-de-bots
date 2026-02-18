package com.tomirapaccioni.botplatform.runtime.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Resumen de una conversación para analytics/dashboard.
 */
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
