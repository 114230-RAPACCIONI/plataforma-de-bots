package com.tomirapaccioni.botplatform.runtime.application.service;

import com.tomirapaccioni.botplatform.runtime.domain.action.ActionParams;
import com.tomirapaccioni.botplatform.runtime.domain.action.ActionResult;
import com.tomirapaccioni.botplatform.runtime.domain.action.ActionType;
import com.tomirapaccioni.botplatform.runtime.domain.action.BotAction;
import com.tomirapaccioni.botplatform.runtime.domain.action.params.AIResponseActionParams;
import com.tomirapaccioni.botplatform.runtime.domain.bot.BotConfig;
import com.tomirapaccioni.botplatform.runtime.domain.conversation.ConversationContext;
import com.tomirapaccioni.botplatform.runtime.domain.intent.Intent;
import com.tomirapaccioni.botplatform.runtime.infrastructure.integration.BotCatalogClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class ActionServiceImpl implements ActionService {

    private final BotCatalogClient botCatalogClient;
    private final IntentMappingService intentMappingService;
    private final Map<ActionType, BotAction> actionRegistry = new HashMap<>();

    @Override
    public ActionResult executeAction(Intent intent, ConversationContext context) {
        ActionType actionType = mapIntentToActionType(intent, context);
        BotConfig botConfig = getBotConfig(context);
        ActionParams params = createAIResponseParams(botConfig);
        return executeActionByType(actionType, context, params);
    }

    @Override
    public ActionResult executeActionByType(ActionType actionType, ConversationContext context, ActionParams params) {
        BotAction action = actionRegistry.get(actionType);
        if (action == null) {
            log.warn("No hay acción registrada para tipo: {}", actionType);
            return ActionResult.failure("Acción no disponible").errorCode("ACTION_NOT_FOUND").build();
        }
        return action.execute(context, params);
    }

    @Override
    public void registerAction(BotAction action) {
        actionRegistry.put(action.getActionType(), action);
    }

    private ActionType mapIntentToActionType(Intent intent, ConversationContext context) {
        String intentName = intent.getName();
        Optional<String> actionTypeStr = intentMappingService.resolveActionType(intentName, null, null);
        if (actionTypeStr.isPresent()) {
            try {
                return ActionType.valueOf(actionTypeStr.get().trim().toUpperCase());
            } catch (IllegalArgumentException e) {
                log.warn("Tipo de acción inválido: {}", actionTypeStr.get());
            }
        }
        return ActionType.AI_RESPONSE;
    }

    private BotConfig getBotConfig(ConversationContext context) {
        try {
            return botCatalogClient.getBotConfig(context.getBotId()).orElse(null);
        } catch (Exception e) {
            log.warn("Error obteniendo config del bot: {}", e.getMessage());
            return null;
        }
    }

    private AIResponseActionParams createAIResponseParams(BotConfig botConfig) {
        AIResponseActionParams.AIResponseActionParamsBuilder builder = AIResponseActionParams.builder();
        if (botConfig != null) {
            builder.systemPrompt(botConfig.getSystemPrompt())
                    .temperature(botConfig.getTemperature())
                    .maxTokens(botConfig.getMaxTokens())
                    .model(botConfig.getModel())
                    .ragEnabled(botConfig.getRagEnabled())
                    .ragTopK(botConfig.getRagTopK());
        } else {
            builder.temperature(0.7).maxTokens(500);
        }
        return builder.build();
    }
}
