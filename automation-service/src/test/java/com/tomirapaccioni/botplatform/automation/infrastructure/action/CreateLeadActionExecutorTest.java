package com.tomirapaccioni.botplatform.automation.infrastructure.action;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpEntity;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("CreateLeadActionExecutor")
class CreateLeadActionExecutorTest {

    @Mock
    private RestTemplate restTemplate;

    private CreateLeadActionExecutor executor;

    @BeforeEach
    void setUp() {
        executor = new CreateLeadActionExecutor(
                restTemplate,
                new com.fasterxml.jackson.databind.ObjectMapper()
        );
        ReflectionTestUtils.setField(executor, "crmUrl", "http://crm:8092");
        ReflectionTestUtils.setField(executor, "internalKey", "secret");
    }

    @Test
    @DisplayName("getActionType returns create_lead")
    void getActionType_returnsCreateLead() {
        assertThat(executor.getActionType()).isEqualTo("create_lead");
    }

    @Test
    @DisplayName("execute with contactId and userId POSTs to CRM internal leads")
    void execute_withContactIdAndUserId_postsToCrm() {
        when(restTemplate.postForEntity(eq("http://crm:8092/api/internal/crm/leads"), any(HttpEntity.class), eq(String.class)))
                .thenReturn(ResponseEntity.ok("{}"));
        Map<String, Object> payload = Map.of("contactId", 10L, "userId", 1L);
        Map<String, Object> config = Map.of("stage", "new", "source", "bot");

        boolean result = executor.execute(config, payload);

        assertThat(result).isTrue();
        verify(restTemplate).postForEntity(eq("http://crm:8092/api/internal/crm/leads"), any(HttpEntity.class), eq(String.class));
    }

    @Test
    @DisplayName("execute without contactId returns false")
    void execute_withoutContactId_returnsFalse() {
        Map<String, Object> payload = Map.of("userId", 1L);
        boolean result = executor.execute(Map.of(), payload);
        assertThat(result).isFalse();
    }

    @Test
    @DisplayName("execute without userId returns false")
    void execute_withoutUserId_returnsFalse() {
        Map<String, Object> payload = Map.of("contactId", 10L);
        boolean result = executor.execute(Map.of(), payload);
        assertThat(result).isFalse();
    }
}
