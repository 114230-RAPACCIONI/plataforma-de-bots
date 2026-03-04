package com.tomirapaccioni.botplatform.crm.listener;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tomirapaccioni.botplatform.crm.application.dto.ContactResponse;
import com.tomirapaccioni.botplatform.crm.application.dto.LinkConversationRequest;
import com.tomirapaccioni.botplatform.crm.application.dto.ResolveContactRequest;
import com.tomirapaccioni.botplatform.crm.application.service.ContactApplicationService;
import com.tomirapaccioni.botplatform.crm.config.RabbitMQEventsConfig;
import com.tomirapaccioni.botplatform.events.EventPayloadKeys;
import com.tomirapaccioni.botplatform.events.PlatformEventEnvelope;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Consume conversation.created desde platform.messages. Crea o resuelve contacto y enlaza la conversación.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.events.rabbitmq.enabled", havingValue = "true")
public class ConversationCreatedConsumer {

    private final ContactApplicationService contactApplicationService;
    private final ObjectMapper objectMapper;

    @RabbitListener(queues = RabbitMQEventsConfig.QUEUE_CRM_CONVERSATIONS)
    public void handleConversationCreated(String messageBody) {
        try {
            PlatformEventEnvelope envelope = objectMapper.readValue(messageBody, PlatformEventEnvelope.class);
            Long userId = envelope.userId();
            if (userId == null) {
                log.debug("conversation.created sin userId, ignorado");
                return;
            }
            Map<String, Object> payload = envelope.payload() != null ? envelope.payload() : Map.of();
            String botId = extractString(payload, EventPayloadKeys.BOT_ID);
            String conversationContextId = extractString(payload, EventPayloadKeys.CONVERSATION_CONTEXT_ID);
            String channel = extractString(payload, EventPayloadKeys.CHANNEL);
            String externalContactId = extractString(payload, EventPayloadKeys.EXTERNAL_CONTACT_ID);
            if (botId == null || conversationContextId == null || channel == null || externalContactId == null) {
                log.warn("conversation.created con payload incompleto: botId={} conversationId={} channel={} externalId={}",
                        botId, conversationContextId, channel, externalContactId);
                return;
            }
            ResolveContactRequest resolveRequest = ResolveContactRequest.builder()
                    .userId(userId)
                    .botId(botId)
                    .channel(channel)
                    .externalId(externalContactId)
                    .build();
            ContactResponse contact = contactApplicationService.getOrCreateContact(resolveRequest);
            LinkConversationRequest linkRequest = LinkConversationRequest.builder()
                    .contactId(contact.getId())
                    .conversationId(conversationContextId)
                    .botId(botId)
                    .channel(channel)
                    .build();
            contactApplicationService.linkConversation(linkRequest);
            log.debug("Contacto enlazado a conversación: contactId={} conversationId={}", contact.getId(), conversationContextId);
        } catch (Exception e) {
            log.warn("Error procesando conversation.created: {}", e.getMessage());
        }
    }

    private static String extractString(Map<String, Object> payload, String key) {
        Object v = payload.get(key);
        return v != null ? v.toString() : null;
    }
}
