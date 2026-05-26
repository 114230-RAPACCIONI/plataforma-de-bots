package com.tomirapaccioni.botplatform.runtime.application.service;

import com.tomirapaccioni.botplatform.runtime.domain.conversation.ConversationContext;
import com.tomirapaccioni.botplatform.runtime.domain.conversation.Message;

import com.tomirapaccioni.botplatform.runtime.application.dto.ConversationSummaryDTO;
import com.tomirapaccioni.botplatform.runtime.application.dto.MessageDTO;

import java.util.List;
import java.util.Optional;

public interface MessageService {

    record GetOrCreateContextResult(ConversationContext context, boolean created) {}

    ConversationContext getOrCreateContext(String sessionId, String botId, String userId);

    /**
     * Igual que getOrCreateContext pero indica si el contexto se creó en esta llamada (para publicar conversation.created solo una vez).
     */
    GetOrCreateContextResult getOrCreateContextWithCreated(String sessionId, String botId, String userId);
    void addMessage(ConversationContext context, Message message);
    Optional<ConversationContext> getContextBySessionId(String sessionId);
    void updateContext(ConversationContext context);
    List<Message> getLastMessages(ConversationContext context, int count);

    /**
     * Resúmenes de conversaciones del usuario (para analytics).
     */
    List<ConversationSummaryDTO> getConversationSummariesByUserId(String userId);

    /**
     * Mensajes de una conversación (por sessionId), verificando que pertenezca al userId.
     */
    List<MessageDTO> getMessagesForSessionAndUser(String sessionId, String userId);

    /**
     * BLOQUE 8 - Inbox responder.
     * Agrega un mensaje del operador humano a una conversación existente.
     * Valida que la conversación pertenezca al userId y devuelve el mensaje creado.
     * Lanza IllegalArgumentException si no se encuentra o no pertenece al user.
     */
    MessageDTO appendOperatorReply(String sessionId, String userId, String agentName, String content);
}
