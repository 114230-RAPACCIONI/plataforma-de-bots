package com.tomirapaccioni.botplatform.runtime.infrastructure.action;

import com.tomirapaccioni.botplatform.runtime.domain.action.ActionParams;
import com.tomirapaccioni.botplatform.runtime.domain.action.ActionResult;
import com.tomirapaccioni.botplatform.runtime.domain.action.ActionType;
import com.tomirapaccioni.botplatform.runtime.domain.action.BotAction;
import com.tomirapaccioni.botplatform.runtime.domain.action.params.AIResponseActionParams;
import com.tomirapaccioni.botplatform.runtime.domain.action.result.AIResponseResultData;
import com.tomirapaccioni.botplatform.runtime.domain.conversation.ConversationContext;
import com.tomirapaccioni.botplatform.runtime.domain.conversation.Message;
import com.tomirapaccioni.botplatform.runtime.infrastructure.ai.OpenAIClient;
import com.tomirapaccioni.botplatform.runtime.infrastructure.integration.KnowledgeClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class AIResponseAction implements BotAction {

    private static final String RAG_CONTEXT_PREFIX = "\n\nContexto de conocimiento (usa esta información si es relevante para responder):\n";

    private final OpenAIClient openAIClient;
    private final KnowledgeClient knowledgeClient;

    @Override
    public ActionResult execute(ConversationContext context, ActionParams params) {
        if (!(params instanceof AIResponseActionParams)) {
            return ActionResult.failure("Parámetros incorrectos").errorCode("INVALID_PARAMS").build();
        }
        AIResponseActionParams aiParams = (AIResponseActionParams) params;
        try {
            String systemPrompt = aiParams.getSystemPrompt() != null ? aiParams.getSystemPrompt() : "Eres un asistente virtual amable y profesional.";
            if (Boolean.TRUE.equals(aiParams.getRagEnabled()) && knowledgeClient.isConfigured()) {
                String query = getLastUserMessage(context);
                int topK = aiParams.getRagTopK() != null && aiParams.getRagTopK() > 0 ? aiParams.getRagTopK() : 5;
                List<String> chunks = knowledgeClient.search(context.getBotId(), query != null ? query : "", topK);
                if (!chunks.isEmpty()) {
                    systemPrompt = systemPrompt + RAG_CONTEXT_PREFIX + String.join("\n\n", chunks);
                }
            }
            Double temperature = aiParams.getTemperature() != null ? aiParams.getTemperature() : 0.7;
            Integer maxTokens = aiParams.getMaxTokens() != null ? aiParams.getMaxTokens() : 500;
            String response = openAIClient.generateResponse(context, systemPrompt, temperature, maxTokens);
            AIResponseResultData resultData = AIResponseResultData.builder()
                    .tokensUsed(response.length() / 4)
                    .modelUsed(aiParams.getModel())
                    .completionTokens(response.length() / 4)
                    .build();
            return ActionResult.success(response).data(resultData).build();
        } catch (Exception e) {
            log.error("Error al generar respuesta: {}", e.getMessage(), e);
            return ActionResult.failure("Error al generar respuesta: " + e.getMessage()).errorCode("AI_GENERATION_ERROR").build();
        }
    }

    private String getLastUserMessage(ConversationContext context) {
        if (context == null || context.getMessages() == null) return null;
        List<Message> messages = context.getMessages();
        for (int i = messages.size() - 1; i >= 0; i--) {
            Message m = messages.get(i);
            if (m != null && m.getRole() == Message.MessageRole.USER && m.getContent() != null && !m.getContent().isBlank()) {
                return m.getContent();
            }
        }
        return null;
    }

    @Override
    public ActionType getActionType() {
        return ActionType.AI_RESPONSE;
    }
}
