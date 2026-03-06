package com.tomirapaccioni.botplatform.runtime.application.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(MockitoExtension.class)
@DisplayName("IntentMappingServiceImpl")
class IntentMappingServiceImplTest {

    @InjectMocks
    private IntentMappingServiceImpl intentMappingService;

    @Test
    @DisplayName("resolveActionType siempre retorna AI_RESPONSE")
    void resolveActionType_siempreRetornaAiResponse() {
        var result = intentMappingService.resolveActionType("GREETING", null, null);

        assertThat(result).isPresent();
        assertThat(result.get()).isEqualTo("AI_RESPONSE");
    }

    @Test
    @DisplayName("resolveActionType con cualquier intent retorna AI_RESPONSE")
    void resolveActionType_cualquierIntent_retornaAiResponse() {
        assertThat(intentMappingService.resolveActionType("UNKNOWN", "CHATBOT", 1L))
                .contains("AI_RESPONSE");
    }
}
