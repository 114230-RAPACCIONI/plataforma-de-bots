package com.tomirapaccioni.botplatform.runtime.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * DTO para mensajes de conversación (inbox).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MessageDTO {
    private Long id;
    private String content;
    private String role;  // USER, ASSISTANT, SYSTEM
    private String sender;
    private LocalDateTime timestamp;
}
