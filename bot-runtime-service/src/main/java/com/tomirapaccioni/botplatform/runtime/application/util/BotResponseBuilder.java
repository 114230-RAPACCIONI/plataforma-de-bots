package com.tomirapaccioni.botplatform.runtime.application.util;

import com.tomirapaccioni.botplatform.runtime.application.dto.BotResponseDTO;
import com.tomirapaccioni.botplatform.runtime.domain.action.ActionResult;
import com.tomirapaccioni.botplatform.runtime.domain.conversation.ConversationContext;
import com.tomirapaccioni.botplatform.runtime.domain.intent.IntentResult;

import java.time.LocalDateTime;

/**
 * Builder para respuestas del bot. Centraliza la construcción de BotResponseDTO.
 */
public final class BotResponseBuilder {

    private BotResponseBuilder() {}

    public static BotResponseDTO success(ConversationContext context, ActionResult actionResult, IntentResult intentResult) {
        return BotResponseDTO.builder()
                .message(actionResult.getMessage())
                .sessionId(context.getSessionId())
                .success(true)
                .timestamp(LocalDateTime.now())
                .requiresConfirmation(intentResult.getRequiresConfirmation())
                .confirmationMessage(intentResult.getConfirmationMessage())
                .requiresMoreInfo(actionResult.getRequiresMoreInfo())
                .requiredInfoType(actionResult.getRequiredInfoType())
                .build();
    }

    public static BotResponseDTO error(String sessionId, String errorMessage, String errorCode) {
        return BotResponseDTO.builder()
                .message(errorMessage)
                .sessionId(sessionId)
                .success(false)
                .errorMessage(errorMessage)
                .errorCode(errorCode)
                .timestamp(LocalDateTime.now())
                .build();
    }
}
