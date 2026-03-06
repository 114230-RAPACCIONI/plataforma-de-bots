package com.tomirapaccioni.botplatform.analytics.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * DTO para mensajes de conversación (inbox, desde bot-runtime).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConversationMessageDTO {
    private Long id;
    private String content;
    private String role;
    private String sender;
    private LocalDateTime timestamp;
}
