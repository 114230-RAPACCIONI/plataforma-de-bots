package com.tomirapaccioni.botplatform.runtime.application.orchestrator;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tomirapaccioni.botplatform.runtime.application.dto.BotRequestDTO;
import com.tomirapaccioni.botplatform.runtime.application.dto.BotResponseDTO;
import com.tomirapaccioni.botplatform.runtime.application.service.ActionService;
import com.tomirapaccioni.botplatform.runtime.application.service.MessageService;
import com.tomirapaccioni.botplatform.runtime.application.util.PlanLimits;
import com.tomirapaccioni.botplatform.runtime.domain.action.ActionResult;
import com.tomirapaccioni.botplatform.runtime.domain.bot.Bot;
import com.tomirapaccioni.botplatform.runtime.domain.conversation.ConversationContext;
import com.tomirapaccioni.botplatform.runtime.domain.conversation.Message;
import com.tomirapaccioni.botplatform.runtime.domain.intent.Intent;
import com.tomirapaccioni.botplatform.runtime.domain.intent.IntentEntities;
import com.tomirapaccioni.botplatform.runtime.domain.intent.IntentResult;
import com.tomirapaccioni.botplatform.runtime.domain.subscription.Subscription;
import com.tomirapaccioni.botplatform.runtime.infrastructure.ai.OpenAIClient;
import com.tomirapaccioni.botplatform.runtime.infrastructure.ai.dto.IntentDetectionDTO;
import com.tomirapaccioni.botplatform.runtime.infrastructure.integration.BotCatalogClient;
import com.tomirapaccioni.botplatform.runtime.infrastructure.integration.SubscriptionClient;
import com.tomirapaccioni.botplatform.runtime.infrastructure.integration.WebhookClient;
import com.tomirapaccioni.botplatform.runtime.infrastructure.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class BotOrchestrator {

    private final BotCatalogClient botCatalogClient;
    private final SubscriptionClient subscriptionClient;
    private final WebhookClient webhookClient;
    private final MessageService messageService;
    private final ActionService actionService;
    private final OpenAIClient openAIClient;
    private final ObjectMapper objectMapper;

    public BotResponseDTO processMessage(BotRequestDTO request) {
        log.info("Procesando mensaje para bot: {}, usuario: {}", request.getBotId(), request.getUserId());

        Long platformUserId = SecurityUtils.getCurrentUserId();
        if (platformUserId == null) {
            return buildErrorResponse(request.getSessionId(), "No autorizado", "UNAUTHORIZED");
        }

        if (!botCatalogClient.isBotActive(request.getBotId())) {
            return buildErrorResponse(request.getSessionId(), "Bot no disponible", "BOT_NOT_FOUND");
        }

        Optional<Subscription> subscriptionOpt = subscriptionClient.getActiveSubscription(platformUserId);
        if (subscriptionOpt.isEmpty()) {
            return buildErrorResponse(request.getSessionId(),
                    "No tienes una suscripción activa. Por favor, suscríbete para usar el bot.",
                    "SUBSCRIPTION_REQUIRED");
        }

        Optional<Bot> botOpt = botCatalogClient.getBotById(request.getBotId());
        if (botOpt.isPresent() && botOpt.get().getUserId() != null && !botOpt.get().getUserId().equals(platformUserId)) {
            return buildErrorResponse(request.getSessionId(), "No tienes acceso a este bot", "FORBIDDEN");
        }

        Subscription subscription = subscriptionOpt.get();
        List<Bot> userBots = botCatalogClient.getBotsByUserId(platformUserId);
        if (!subscriptionClient.canCreateBot(platformUserId, userBots.size())) {
            if (botOpt.isEmpty()) {
                return buildErrorResponse(request.getSessionId(),
                        "Has alcanzado el límite de bots de tu plan.",
                        "BOT_LIMIT_EXCEEDED");
            }
        }

        if (!subscriptionClient.canProcessMessage(platformUserId)) {
            int limit = PlanLimits.getMessageLimit(subscription.getPlan());
            return buildErrorResponse(request.getSessionId(),
                    String.format("Has alcanzado el límite de mensajes de tu plan (%d mensajes/mes).", limit),
                    "MESSAGE_LIMIT_EXCEEDED");
        }

        ConversationContext context = messageService.getOrCreateContext(
                request.getSessionId() != null ? request.getSessionId() : generateSessionId(request),
                request.getBotId(),
                request.getUserId());

        Message userMessage = Message.builder()
                .content(request.getMessage())
                .role(Message.MessageRole.USER)
                .sender(request.getUserId())
                .timestamp(LocalDateTime.now())
                .metadata(request.getMetadata() != null ? request.getMetadata().toString() : null)
                .build();
        messageService.addMessage(context, userMessage);

        IntentResult intentResult = detectIntent(context, request.getMessage());
        if (!intentResult.getSuccess()) {
            return buildErrorResponse(context.getSessionId(), "No pude entender tu mensaje. ¿Podrías reformularlo?", "INTENT_DETECTION_FAILED");
        }

        Intent intent = intentResult.getPrimaryIntent();
        ActionResult actionResult = actionService.executeAction(intent, context);

        if (actionResult.getSuccess() && actionResult.getMessage() != null) {
            Message botMessage = Message.builder()
                    .content(actionResult.getMessage())
                    .role(Message.MessageRole.ASSISTANT)
                    .sender(request.getBotId())
                    .timestamp(LocalDateTime.now())
                    .build();
            messageService.addMessage(context, botMessage);
            // Idempotencia: requestId del cliente, o sessionId+hash(mensaje) para deduplicar reintentos
            String idempotencyKey = request.getRequestId() != null && !request.getRequestId().isBlank()
                    ? request.getRequestId()
                    : (request.getSessionId() != null && request.getMessage() != null
                            ? request.getSessionId() + "-" + Integer.toHexString((request.getSessionId() + "|" + request.getMessage()).hashCode())
                            : null);
            subscriptionClient.recordMessage(platformUserId, idempotencyKey);
            webhookClient.dispatch(platformUserId, "message_processed", Map.of(
                    "botId", request.getBotId(),
                    "sessionId", context.getSessionId(),
                    "userId", request.getUserId()
            ));
        }

        return buildSuccessResponse(context, actionResult, intentResult);
    }

    private IntentResult detectIntent(ConversationContext context, String message) {
        try {
            IntentDetectionDTO dto = openAIClient.detectIntent(message, context);
            Intent intent = Intent.builder()
                    .name(dto.getIntentName())
                    .description(dto.getDescription())
                    .confidence(dto.getConfidence())
                    .build();
            if (dto.getEntitiesJson() != null && !dto.getEntitiesJson().isEmpty()) {
                try {
                    Map<String, Object> entitiesMap = objectMapper.readValue(dto.getEntitiesJson(), Map.class);
                    intent.setEntities(objectMapper.convertValue(entitiesMap, IntentEntities.class));
                } catch (Exception ignored) {}
            }
            return IntentResult.success(intent, dto.getDetectionMethod());
        } catch (Exception e) {
            log.error("Error al detectar intención: {}", e.getMessage(), e);
            return IntentResult.failure("Error al detectar intención: " + e.getMessage());
        }
    }

    private BotResponseDTO buildSuccessResponse(ConversationContext context, ActionResult actionResult, IntentResult intentResult) {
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

    private BotResponseDTO buildErrorResponse(String sessionId, String errorMessage, String errorCode) {
        return BotResponseDTO.builder()
                .message(errorMessage)
                .sessionId(sessionId)
                .success(false)
                .errorMessage(errorMessage)
                .errorCode(errorCode)
                .timestamp(LocalDateTime.now())
                .build();
    }

    private String generateSessionId(BotRequestDTO request) {
        return "session-" + request.getBotId() + "-" + request.getUserId() + "-" + System.currentTimeMillis();
    }
}
