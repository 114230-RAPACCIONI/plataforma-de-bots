package com.tomirapaccioni.botplatform.automation.application.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tomirapaccioni.botplatform.automation.application.dto.AutomationExecutionResponse;
import com.tomirapaccioni.botplatform.automation.application.dto.AutomationRuleRequest;
import com.tomirapaccioni.botplatform.automation.application.dto.AutomationRuleResponse;
import com.tomirapaccioni.botplatform.automation.domain.AutomationExecution;
import com.tomirapaccioni.botplatform.automation.domain.AutomationRule;
import com.tomirapaccioni.botplatform.automation.infrastructure.persistence.AutomationExecutionRepository;
import com.tomirapaccioni.botplatform.automation.infrastructure.persistence.AutomationRuleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Servicio de reglas de automatización: CRUD, evaluación de triggers y registro de ejecuciones.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AutomationRuleService {

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};
    private static final TypeReference<List<Map<String, Object>>> LIST_MAP_TYPE = new TypeReference<>() {};

    private final AutomationRuleRepository ruleRepository;
    private final AutomationExecutionRepository executionRepository;
    private final ObjectMapper objectMapper;

    public List<AutomationRuleResponse> listByUserId(Long userId) {
        return ruleRepository.findByUserId(userId).stream()
            .map(this::toResponse)
            .collect(Collectors.toList());
    }

    public List<AutomationRule> listActiveByUserId(Long userId) {
        return ruleRepository.findByUserIdAndActiveTrue(userId);
    }

    /**
     * Reglas activas cuyo trigger_event_type coincide y cuyos trigger_filters coinciden con el payload.
     */
    public List<AutomationRule> findMatchingRules(String eventType, Long userId, Map<String, Object> payload) {
        if (eventType == null || eventType.isBlank() || userId == null) {
            return List.of();
        }
        List<AutomationRule> byUserAndType = ruleRepository.findByUserIdAndTriggerEventTypeAndActiveTrue(userId, eventType);
        List<AutomationRule> result = new ArrayList<>();
        for (AutomationRule rule : byUserAndType) {
            if (matchesFilters(rule.getTriggerFilters(), payload)) {
                result.add(rule);
            }
        }
        return result;
    }

    /**
     * True si triggerFilters está vacío o si cada clave del filtro tiene el mismo valor en payload.
     */
    public boolean matchesFilters(String triggerFiltersJson, Map<String, Object> payload) {
        if (triggerFiltersJson == null || triggerFiltersJson.isBlank()) return true;
        try {
            Map<String, Object> filters = objectMapper.readValue(triggerFiltersJson, MAP_TYPE);
            if (filters == null || filters.isEmpty()) return true;
            for (Map.Entry<String, Object> e : filters.entrySet()) {
                Object payloadVal = payload != null ? payload.get(e.getKey()) : null;
                if (payloadVal == null && e.getValue() != null) return false;
                String filterStr = e.getValue() != null ? e.getValue().toString() : null;
                String payloadStr = payloadVal != null ? payloadVal.toString() : null;
                if (filterStr == null && payloadStr == null) continue;
                if (filterStr == null || !filterStr.equals(payloadStr)) return false;
            }
            return true;
        } catch (Exception ex) {
            log.warn("Invalid trigger_filters JSON: {}", ex.getMessage());
            return false;
        }
    }

    public boolean alreadyExecuted(String eventId, Long ruleId) {
        return executionRepository.existsByEventIdAndRuleIdAndStatusIn(
            eventId, ruleId, List.of(AutomationExecution.ExecutionStatus.PENDING, AutomationExecution.ExecutionStatus.SUCCESS));
    }

    @Transactional
    public AutomationExecution recordExecution(Long ruleId, String eventId, AutomationExecution.ExecutionStatus status, String errorMessage) {
        Optional<AutomationExecution> existing = executionRepository.findByEventIdAndRuleId(eventId, ruleId);
        if (existing.isPresent()) {
            AutomationExecution ex = existing.get();
            ex.setStatus(status);
            ex.setExecutedAt(LocalDateTime.now());
            ex.setErrorMessage(errorMessage);
            return executionRepository.save(ex);
        }
        AutomationExecution execution = AutomationExecution.builder()
            .ruleId(ruleId)
            .eventId(eventId)
            .status(status)
            .executedAt(LocalDateTime.now())
            .errorMessage(errorMessage)
            .build();
        return executionRepository.save(execution);
    }

    public Optional<AutomationRuleResponse> getByIdAndUserId(Long id, Long userId) {
        return ruleRepository.findById(id)
            .filter(r -> r.getUserId().equals(userId))
            .map(this::toResponse);
    }

    @Transactional
    public AutomationRuleResponse create(Long userId, AutomationRuleRequest request) {
        AutomationRule rule = AutomationRule.builder()
            .name(request.getName())
            .userId(userId)
            .triggerEventType(request.getTriggerEventType())
            .triggerFilters(request.getTriggerFilters())
            .actions(request.getActions())
            .active(request.getActive() != null ? request.getActive() : true)
            .build();
        rule = ruleRepository.save(rule);
        return toResponse(rule);
    }

    @Transactional
    public Optional<AutomationRuleResponse> update(Long id, Long userId, AutomationRuleRequest request) {
        return ruleRepository.findById(id)
            .filter(r -> r.getUserId().equals(userId))
            .map(rule -> {
                rule.setName(request.getName());
                rule.setTriggerEventType(request.getTriggerEventType());
                rule.setTriggerFilters(request.getTriggerFilters());
                rule.setActions(request.getActions());
                if (request.getActive() != null) rule.setActive(request.getActive());
                return toResponse(ruleRepository.save(rule));
            });
    }

    @Transactional
    public boolean delete(Long id, Long userId) {
        return ruleRepository.findById(id)
            .filter(r -> r.getUserId().equals(userId))
            .map(rule -> {
                ruleRepository.delete(rule);
                return true;
            })
            .orElse(false);
    }

    public List<AutomationExecutionResponse> listExecutionsByRuleId(Long ruleId, Long userId, int limit) {
        Optional<AutomationRule> rule = ruleRepository.findById(ruleId);
        if (rule.isEmpty() || !rule.get().getUserId().equals(userId)) return List.of();
        return executionRepository.findByRuleIdOrderByExecutedAtDesc(ruleId, PageRequest.of(0, limit))
            .stream()
            .map(this::toExecutionResponse)
            .collect(Collectors.toList());
    }

    public Optional<AutomationRule> getRuleById(Long id) {
        return ruleRepository.findById(id);
    }

    private AutomationRuleResponse toResponse(AutomationRule r) {
        return AutomationRuleResponse.builder()
            .id(r.getId())
            .name(r.getName())
            .userId(r.getUserId())
            .triggerEventType(r.getTriggerEventType())
            .triggerFilters(r.getTriggerFilters())
            .actions(r.getActions())
            .active(r.getActive())
            .createdAt(r.getCreatedAt())
            .updatedAt(r.getUpdatedAt())
            .build();
    }

    private AutomationExecutionResponse toExecutionResponse(AutomationExecution e) {
        return AutomationExecutionResponse.builder()
            .id(e.getId())
            .ruleId(e.getRuleId())
            .eventId(e.getEventId())
            .status(e.getStatus())
            .executedAt(e.getExecutedAt())
            .errorMessage(e.getErrorMessage())
            .build();
    }
}
