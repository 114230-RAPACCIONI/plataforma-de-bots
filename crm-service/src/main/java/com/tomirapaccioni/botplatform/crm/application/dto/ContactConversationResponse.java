package com.tomirapaccioni.botplatform.crm.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ContactConversationResponse {

    private Long id;
    private String conversationId;
    private String botId;
    private String channel;
    private LocalDateTime startedAt;
    private LocalDateTime endedAt;
}
