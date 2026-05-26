package com.tomirapaccioni.botplatform.automation.application.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tomirapaccioni.botplatform.automation.application.port.ActionExecutor;
import com.tomirapaccioni.botplatform.automation.domain.AutomationExecution;
import com.tomirapaccioni.botplatform.automation.domain.AutomationRule;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

/**
 * Orquesta la ejecución de reglas ante un evento: matchea reglas, idempotencia, ejecuta acciones en secuencia.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AutomationExecutionService {

    private static final TypeReference<List<Map<String, Object>>> LIST_MAP_TYPE = new TypeReference<>() {};

    private final AutomationRuleService ruleService;
    private final List<ActionExecutor> actionExecutors;
    private final ObjectMapper objectMapper;

    /**
     * Procesa un evento: encuentra reglas que aplican, comprueba idempotencia y ejecuta acciones.
     */
    @Transactional
    public void processEvent(String eventId, String eventType, Long userId, Map<String, Object> payload) {
        if (eventId == null || eventType == null || userId == null) return;
        List<AutomationRule> rules = ruleService.findMatchingRules(eventType, userId, payload);
        Map<String, Object> enrichedPayload = new java.util.HashMap<>(payload != null ? payload : Map.of());
        enrichedPayload.put("userId", userId);
        for (AutomationRule rule : rules) {
            if (ruleService.alreadyExecuted(eventId, rule.getId())) {
                log.debug("Rule {} already executed for event {}", rule.getId(), eventId);
                continue;
            }
            ruleService.recordExecution(rule.getId(), eventId, AutomationExecution.ExecutionStatus.PENDING, null);
            String errorMessage = null;
            boolean success = runActions(rule, enrichedPayload);
            if (!success) {
                errorMessage = "One or more actions failed";
            }
            ruleService.recordExecution(
                rule.getId(),
                eventId,
                success ? AutomationExecution.ExecutionStatus.SUCCESS : AutomationExecution.ExecutionStatus.FAILED,
                errorMessage
            );
        }
    }

    /**
     * Ejecuta las acciones de la regla en secuencia. Devuelve false si alguna falla.
     */
    public boolean runActions(AutomationRule rule, Map<String, Object> eventPayload) {
        if (rule.getActions() == null || rule.getActions().isBlank()) return true;
        try {
            List<Map<String, Object>> actions = objectMapper.readValue(rule.getActions(), LIST_MAP_TYPE);
            if (actions == null) return true;
            for (Map<String, Object> action : actions) {
                String type = action != null && action.get("type") != null ? action.get("type").toString() : null;
                if (type == null || type.isBlank()) continue;
                @SuppressWarnings("unchecked")
                Map<String, Object> config = action.get("config") instanceof Map ? (Map<String, Object>) action.get("config") : Map.of();
                ActionExecutor executor = actionExecutors.stream()
                    .filter(e -> type.equals(e.getActionType()))
                    .findFirst()
                    .orElse(null);
                if (executor == null) {
                    log.warn("Unknown action type: {}", type);
                    return false;
                }
                if (!executor.execute(config != null ? config : Map.of(), eventPayload != null ? eventPayload : Map.of())) {
                    log.warn("Action {} failed for rule {}", type, rule.getId());
                    return false;
                }
            }
            return true;
        } catch (Exception e) {
            log.warn("Failed to parse or run actions for rule {}: {}", rule.getId(), e.getMessage());
            return false;
        }
    }
}
