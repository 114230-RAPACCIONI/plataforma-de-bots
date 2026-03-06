package com.tomirapaccioni.botplatform.automation.application.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tomirapaccioni.botplatform.automation.application.dto.AutomationRuleRequest;
import com.tomirapaccioni.botplatform.automation.application.dto.AutomationRuleResponse;
import com.tomirapaccioni.botplatform.automation.domain.AutomationExecution;
import com.tomirapaccioni.botplatform.automation.domain.AutomationRule;
import com.tomirapaccioni.botplatform.automation.infrastructure.persistence.AutomationExecutionRepository;
import com.tomirapaccioni.botplatform.automation.infrastructure.persistence.AutomationRuleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("AutomationRuleService")
class AutomationRuleServiceTest {

    @Mock
    private AutomationRuleRepository ruleRepository;
    @Mock
    private AutomationExecutionRepository executionRepository;

    private AutomationRuleService service;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        service = new AutomationRuleService(ruleRepository, executionRepository, objectMapper);
    }

    @Test
    @DisplayName("matchesFilters: sin filtros retorna true")
    void matchesFilters_emptyReturnsTrue() {
        assertThat(service.matchesFilters(null, Map.of())).isTrue();
        assertThat(service.matchesFilters("", Map.of("botId", "b1"))).isTrue();
        assertThat(service.matchesFilters("{}", Map.of())).isTrue();
    }

    @Test
    @DisplayName("matchesFilters: payload cumple filtros retorna true")
    void matchesFilters_matchingReturnsTrue() throws Exception {
        String filters = objectMapper.writeValueAsString(Map.of("botId", "b1", "channel", "whatsapp"));
        Map<String, Object> payload = Map.of("botId", "b1", "channel", "whatsapp");
        assertThat(service.matchesFilters(filters, payload)).isTrue();
    }

    @Test
    @DisplayName("matchesFilters: payload no cumple retorna false")
    void matchesFilters_notMatchingReturnsFalse() throws Exception {
        String filters = objectMapper.writeValueAsString(Map.of("botId", "b1"));
        Map<String, Object> payload = Map.of("botId", "b2");
        assertThat(service.matchesFilters(filters, payload)).isFalse();
    }

    @Test
    @DisplayName("create: persiste regla y retorna response")
    void create_persistsAndReturnsResponse() {
        Long userId = 1L;
        AutomationRuleRequest request = AutomationRuleRequest.builder()
            .name("Test rule")
            .triggerEventType("message.responded")
            .triggerFilters("{}")
            .actions("[{\"type\":\"send_webhook\",\"config\":{\"url\":\"https://example.com\"}}]")
            .active(true)
            .build();
        when(ruleRepository.save(any(AutomationRule.class))).thenAnswer(inv -> {
            AutomationRule r = inv.getArgument(0);
            r.setId(100L);
            return r;
        });

        AutomationRuleResponse response = service.create(userId, request);

        assertThat(response).isNotNull();
        assertThat(response.getName()).isEqualTo("Test rule");
        assertThat(response.getUserId()).isEqualTo(userId);
        assertThat(response.getTriggerEventType()).isEqualTo("message.responded");
        verify(ruleRepository).save(any(AutomationRule.class));
    }

    @Test
    @DisplayName("alreadyExecuted: existe PENDING retorna true")
    void alreadyExecuted_existsPendingReturnsTrue() {
        when(executionRepository.existsByEventIdAndRuleIdAndStatusIn(
            "ev-1", 1L, List.of(AutomationExecution.ExecutionStatus.PENDING, AutomationExecution.ExecutionStatus.SUCCESS)))
            .thenReturn(true);
        assertThat(service.alreadyExecuted("ev-1", 1L)).isTrue();
    }

    @Test
    @DisplayName("getByIdAndUserId: regla de otro usuario retorna empty")
    void getByIdAndUserId_otherUserReturnsEmpty() {
        AutomationRule rule = new AutomationRule();
        rule.setId(1L);
        rule.setUserId(2L);
        when(ruleRepository.findById(1L)).thenReturn(Optional.of(rule));
        assertThat(service.getByIdAndUserId(1L, 1L)).isEmpty();
    }
}
