package com.tomirapaccioni.botplatform.crm.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LinkConversationRequest {

    @NotNull
    private Long contactId;

    @NotBlank
    private String conversationId;

    @NotBlank
    private String botId;

    @NotBlank
    private String channel;
}
