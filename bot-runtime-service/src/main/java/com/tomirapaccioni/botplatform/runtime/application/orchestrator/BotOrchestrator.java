package com.tomirapaccioni.botplatform.runtime.application.orchestrator;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tomirapaccioni.botplatform.runtime.application.dto.BotRequestDTO;
import com.tomirapaccioni.botplatform.runtime.application.dto.BotResponseDTO;
import com.tomirapaccioni.botplatform.runtime.application.port.SecurityContextProvider;
import com.tomirapaccioni.botplatform.runtime.application.service.ActionService;
import com.tomirapaccioni.botplatform.runtime.application.service.MessageService;
import com.tomirapaccioni.botplatform.runtime.application.util.BotResponseBuilder;
import com.tomirapaccioni.botplatform.runtime.application.util.IdempotencyKeyGenerator;
import com.tomirapaccioni.botplatform.runtime.application.util.PlanLimits;
import com.tomirapaccioni.botplatform.runtime.application.util.SessionIdGenerator;
import com.tomirapaccioni.botplatform.runtime.domain.action.ActionResult;
import com.tomirapaccioni.botplatform.runtime.domain.bot.Bot;
import com.tomirapaccioni.botplatform.runtime.domain.conversation.ConversationContext;
import com.tomirapaccioni.botplatform.runtime.domain.conversation.Message;
import com.tomirapaccioni.botplatform.runtime.domain.intent.Intent;
import com.tomirapaccioni.botplatform.runtime.domain.intent.IntentEntities;
import com.tomirapaccioni.botplatform.events.EventPayloadKeys;
import com.tomirapaccioni.botplatform.events.EventType;
import com.tomirapaccioni.botplatform.runtime.application.port.PlatformEventPublisher;
import com.tomirapaccioni.botplatform.runtime.domain.intent.IntentResult;
import com.tomirapaccioni.botplatform.runtime.domain.subscription.Subscription;
import com.tomirapaccioni.botplatform.runtime.infrastructure.ai.OpenAIClient;
import com.tomirapaccioni.botplatform.runtime.infrastructure.ai.dto.IntentDetectionDTO;
import com.tomirapaccioni.botplatform.runtime.infrastructure.integration.BotCatalogClient;
import com.tomirapaccioni.botplatform.runtime.infrastructure.integration.SubscriptionClient;
import com.tomirapaccioni.botplatform.runtime.infrastructure.integration.WebhookClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class BotOrchestrator {

    @Value("${app.events.rabbitmq.enabled:false}")
    private boolean eventsRabbitmqEnabled;

    private final BotCatalogClient botCatalogClient;
    private final SubscriptionClient subscriptionClient;
    private final WebhookClient webhookClient;
    private final PlatformEventPublisher platformEventPublisher;
    private final MessageService messageService;
    private final ActionService actionService;
    private final OpenAIClient openAIClient;
    private final ObjectMapper objectMapper;
    private final SecurityContextProvider securityContextProvider;

    public BotResponseDTO processMessage(BotRequestDTO request) {
        log.info("Procesando mensaje para bot: {}, usuario: {}", request.getBotId(), request.getUserId());
        long startMs = System.currentTimeMillis();

        Optional<BotResponseDTO> authError = validateAuthorization(request.getSessionId());
        if (authError.isPresent()) return authError.get();

        Optional<BotResponseDTO> botActiveError = validateBotActive(request.getBotId(), request.getSessionId());
        if (botActiveError.isPresent()) return botActiveError.get();

        Optional<Subscription> subscriptionOpt = subscriptionClient.getActiveSubscription(
                securityContextProvider.getCurrentUserId());
        Optional<BotResponseDTO> subscriptionError = validateSubscription(subscriptionOpt, request.getSessionId());
        if (subscriptionError.isPresent()) return subscriptionError.get();

        Subscription subscription = subscriptionOpt.get();
        Optional<Bot> botOpt = botCatalogClient.getBotById(request.getBotId());
        Optional<BotResponseDTO> accessError = validateBotAccess(botOpt, request.getSessionId());
        if (accessError.isPresent()) return accessError.get();

        List<Bot> userBots = botCatalogClient.getBotsByUserId(securityContextProvider.getCurrentUserId());
        Optional<BotResponseDTO> limitError = validateBotLimit(botOpt, userBots, request.getSessionId());
        if (limitError.isPresent()) return limitError.get();

        Optional<BotResponseDTO> messageLimitError = validateMessageLimit(subscription, request.getSessionId());
        if (messageLimitError.isPresent()) return messageLimitError.get();

        String sessionId = resolveSessionId(request);
        MessageService.GetOrCreateContextResult result = messageService.getOrCreateContextWithCreated(sessionId, request.getBotId(), request.getUserId());
        ConversationContext context = result.context();
        if (result.created()) {
            publishConversationCreated(request, context);
        }

        Message userMessage = buildUserMessage(request);
        messageService.addMessage(context, userMessage);
        publishMessageReceived(request, context, request.getMessage());

        IntentResult intentResult = detectIntent(context, request.getMessage());
        if (!intentResult.getSuccess()) {
            return BotResponseBuilder.error(context.getSessionId(),
                    "No pude entender tu mensaje. ¿Podrías reformularlo?", "INTENT_DETECTION_FAILED");
        }

        Intent intent = intentResult.getPrimaryIntent();
        ActionResult actionResult = actionService.executeAction(intent, context);

        if (actionResult.getSuccess() && actionResult.getMessage() != null) {
            persistBotResponseAndNotify(request, context, actionResult);
            long latencyMs = System.currentTimeMillis() - startMs;
            publishMessageRespondedEvent(request, context, intent, latencyMs);
        }

        return BotResponseBuilder.success(context, actionResult, intentResult);
    }

    Optional<BotResponseDTO> validateAuthorization(String sessionId) {
        Long platformUserId = securityContextProvider.getCurrentUserId();
        if (platformUserId == null) {
            return Optional.of(BotResponseBuilder.error(sessionId, "No autorizado", "UNAUTHORIZED"));
        }
        return Optional.empty();
    }

    Optional<BotResponseDTO> validateBotActive(String botId, String sessionId) {
        if (!botCatalogClient.isBotActive(botId)) {
            return Optional.of(BotResponseBuilder.error(sessionId, "Bot no disponible", "BOT_NOT_FOUND"));
        }
        return Optional.empty();
    }

    Optional<BotResponseDTO> validateSubscription(Optional<Subscription> subscriptionOpt, String sessionId) {
        if (subscriptionOpt.isEmpty()) {
            return Optional.of(BotResponseBuilder.error(sessionId,
                    "No tienes una suscripción activa. Por favor, suscríbete para usar el bot.",
                    "SUBSCRIPTION_REQUIRED"));
        }
        return Optional.empty();
    }

    Optional<BotResponseDTO> validateBotAccess(Optional<Bot> botOpt, String sessionId) {
        Long platformUserId = securityContextProvider.getCurrentUserId();
        if (botOpt.isPresent() && botOpt.get().getUserId() != null
                && !botOpt.get().getUserId().equals(platformUserId)) {
            return Optional.of(BotResponseBuilder.error(sessionId, "No tienes acceso a este bot", "FORBIDDEN"));
        }
        return Optional.empty();
    }

    Optional<BotResponseDTO> validateBotLimit(Optional<Bot> botOpt, List<Bot> userBots, String sessionId) {
        Long platformUserId = securityContextProvider.getCurrentUserId();
        if (!subscriptionClient.canCreateBot(platformUserId, userBots.size()) && botOpt.isEmpty()) {
            return Optional.of(BotResponseBuilder.error(sessionId,
                    "Has alcanzado el límite de bots de tu plan.", "BOT_LIMIT_EXCEEDED"));
        }
        return Optional.empty();
    }

    Optional<BotResponseDTO> validateMessageLimit(Subscription subscription, String sessionId) {
        Long platformUserId = securityContextProvider.getCurrentUserId();
        if (!subscriptionClient.canProcessMessage(platformUserId)) {
            int limit = PlanLimits.getMessageLimit(subscription.getPlan());
            return Optional.of(BotResponseBuilder.error(sessionId,
                    String.format("Has alcanzado el límite de mensajes de tu plan (%d mensajes/mes).", limit),
                    "MESSAGE_LIMIT_EXCEEDED"));
        }
        return Optional.empty();
    }

    private String resolveSessionId(BotRequestDTO request) {
        return request.getSessionId() != null ? request.getSessionId() : SessionIdGenerator.generate(request);
    }

    private Message buildUserMessage(BotRequestDTO request) {
        return Message.builder()
                .content(request.getMessage())
                .role(Message.MessageRole.USER)
                .sender(request.getUserId())
                .timestamp(LocalDateTime.now())
                .metadata(request.getMetadata() != null ? request.getMetadata().toString() : null)
                .build();
    }

    private void persistBotResponseAndNotify(BotRequestDTO request, ConversationContext context,
                                             ActionResult actionResult) {
        Message botMessage = Message.builder()
                .content(actionResult.getMessage())
                .role(Message.MessageRole.ASSISTANT)
                .sender(request.getBotId())
                .timestamp(LocalDateTime.now())
                .build();
        messageService.addMessage(context, botMessage);

        String idempotencyKey = IdempotencyKeyGenerator.generate(request, context.getSessionId());
        subscriptionClient.recordMessage(securityContextProvider.getCurrentUserId(), idempotencyKey);
        if (!eventsRabbitmqEnabled) {
            webhookClient.dispatch(securityContextProvider.getCurrentUserId(), "message_processed", buildMessageProcessedPayload(request, context));
        }
    }

    /**
     * Publica message.received cuando el usuario envía un mensaje al bot (antes de generar respuesta).
     * Permite a automation-service y otros consumidores reaccionar "al recibir".
     */
    private void publishMessageReceived(BotRequestDTO request, ConversationContext context, String messageContent) {
        Long userId = securityContextProvider.getCurrentUserId();
        if (userId == null) return;
        Map<String, Object> payload = new HashMap<>();
        payload.put(EventPayloadKeys.BOT_ID, request.getBotId());
        payload.put(EventPayloadKeys.SESSION_ID, context.getSessionId());
        payload.put(EventPayloadKeys.CONVERSATION_CONTEXT_ID, context.getId() != null ? String.valueOf(context.getId()) : "");
        payload.put(EventPayloadKeys.CONTENT, messageContent != null ? messageContent : "");
        payload.put("timestamp", java.time.Instant.now().toString());
        platformEventPublisher.publish(EventType.MESSAGE_RECEIVED, userId, payload);
    }

    /**
     * Publica conversation.created para que crm-service (y otros consumidores) creen/enlacen contacto y conversación.
     * Solo cuando el contexto es nuevo (primera interacción).
     */
    private void publishConversationCreated(BotRequestDTO request, ConversationContext context) {
        Long userId = securityContextProvider.getCurrentUserId();
        if (userId == null) return;
        Map<String, Object> payload = buildConversationCreatedPayload(request, context);
        platformEventPublisher.publish(EventType.CONVERSATION_CREATED, userId, payload);
    }

    /**
     * Publica evento message.responded al bus (RabbitMQ si está habilitado). Se mantiene además la llamada HTTP a webhook.
     */
    private void publishMessageRespondedEvent(BotRequestDTO request, ConversationContext context, Intent intent, long latencyMs) {
        Map<String, Object> payload = buildMessageProcessedPayload(request, context);
        payload.put(EventPayloadKeys.CONVERSATION_CONTEXT_ID, context.getId() != null ? String.valueOf(context.getId()) : "");
        payload.put(EventPayloadKeys.CHANNEL, payload.get("channel"));
        payload.put(EventPayloadKeys.EXTERNAL_CONTACT_ID, payload.get("external_contact_id"));
        payload.put(EventPayloadKeys.INTENT, intent != null ? intent.getName() : null);
        payload.put(EventPayloadKeys.SUCCESS, true);
        payload.put(EventPayloadKeys.LATENCY_MS, latencyMs);
        platformEventPublisher.publish(EventType.MESSAGE_RESPONDED, securityContextProvider.getCurrentUserId(), payload);
    }

    private Map<String, Object> buildConversationCreatedPayload(BotRequestDTO request, ConversationContext context) {
        Map<String, Object> payload = new HashMap<>();
        payload.put(EventPayloadKeys.BOT_ID, request.getBotId());
        payload.put(EventPayloadKeys.CONVERSATION_CONTEXT_ID, context.getId() != null ? String.valueOf(context.getId()) : "");
        String channel = "api";
        if (request.getMetadata() != null && request.getMetadata().get("channel") != null) {
            channel = String.valueOf(request.getMetadata().get("channel"));
        }
        payload.put(EventPayloadKeys.CHANNEL, channel);
        String externalContactId = context.getSessionId();
        if (request.getMetadata() != null && request.getMetadata().get("externalContactId") != null) {
            externalContactId = String.valueOf(request.getMetadata().get("externalContactId"));
        }
        payload.put(EventPayloadKeys.EXTERNAL_CONTACT_ID, externalContactId);
        return payload;
    }

    /**
     * Construye el payload del webhook message_processed con campos para CRM (conversationId, channel, external_contact_id).
     * Ver docs/WEBHOOK_PAYLOAD_SPEC.md.
     */
    Map<String, Object> buildMessageProcessedPayload(BotRequestDTO request, ConversationContext context) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("botId", request.getBotId());
        payload.put("userId", request.getUserId());
        payload.put("sessionId", context.getSessionId());
        payload.put("conversationId", context.getId() != null ? String.valueOf(context.getId()) : "");
        String channel = "api";
        if (request.getMetadata() != null && request.getMetadata().get("channel") != null) {
            channel = String.valueOf(request.getMetadata().get("channel"));
        }
        payload.put("channel", channel);
        String externalContactId = context.getSessionId();
        if (request.getMetadata() != null && request.getMetadata().get("externalContactId") != null) {
            externalContactId = String.valueOf(request.getMetadata().get("externalContactId"));
        }
        payload.put("external_contact_id", externalContactId);
        return payload;
    }

    IntentResult detectIntent(ConversationContext context, String message) {
        try {
            IntentDetectionDTO dto = openAIClient.detectIntent(message, context);
            Intent intent = buildIntentFromDto(dto);
            return IntentResult.success(intent, dto.getDetectionMethod());
        } catch (Exception e) {
            log.error("Error al detectar intención: {}", e.getMessage(), e);
            return IntentResult.failure("Error al detectar intención: " + e.getMessage());
        }
    }

    private Intent buildIntentFromDto(IntentDetectionDTO dto) {
        Intent intent = Intent.builder()
                .name(dto.getIntentName())
                .description(dto.getDescription())
                .confidence(dto.getConfidence())
                .build();
        if (dto.getEntitiesJson() != null && !dto.getEntitiesJson().isEmpty()) {
            try {
                Map<String, Object> entitiesMap = objectMapper.readValue(dto.getEntitiesJson(), Map.class);
                intent.setEntities(objectMapper.convertValue(entitiesMap, IntentEntities.class));
            } catch (Exception ignored) {
                // Entities opcionales
            }
        }
        return intent;
    }
}
