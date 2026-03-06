package com.tomirapaccioni.botplatform.runtime.application.service;

import com.tomirapaccioni.botplatform.runtime.domain.action.ActionParams;
import com.tomirapaccioni.botplatform.runtime.domain.action.ActionResult;
import com.tomirapaccioni.botplatform.runtime.domain.action.ActionType;
import com.tomirapaccioni.botplatform.runtime.domain.action.BotAction;
import com.tomirapaccioni.botplatform.runtime.domain.bot.BotConfig;
import com.tomirapaccioni.botplatform.runtime.domain.conversation.ConversationContext;
import com.tomirapaccioni.botplatform.runtime.domain.intent.Intent;
import com.tomirapaccioni.botplatform.runtime.infrastructure.integration.BotCatalogClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("ActionServiceImpl")
class ActionServiceImplTest {

    @Mock
    private BotCatalogClient botCatalogClient;
    @Mock
    private IntentMappingService intentMappingService;
    @Mock
    private BotAction mockAction;

    @InjectMocks
    private ActionServiceImpl actionService;

    private ConversationContext context;
    private Intent intent;

    @BeforeEach
    void setUp() {
        context = ConversationContext.builder()
                .sessionId("session-1")
                .botId("bot-1")
                .userId("user-1")
                .build();
        intent = Intent.builder().name("GREETING").build();
    }

    @Test
    @DisplayName("executeAction retorna ACTION_NOT_FOUND cuando no hay acción registrada")
    void executeAction_sinAccionRegistrada_retornaActionNotFound() {
        when(intentMappingService.resolveActionType(anyString(), any(), any())).thenReturn(Optional.of("AI_RESPONSE"));
        when(botCatalogClient.getBotConfig("bot-1")).thenReturn(Optional.empty());

        ActionResult result = actionService.executeAction(intent, context);

        assertThat(result.getSuccess()).isFalse();
        assertThat(result.getErrorCode()).isEqualTo("ACTION_NOT_FOUND");
    }

    @Test
    @DisplayName("executeAction ejecuta acción cuando está registrada")
    void executeAction_conAccionRegistrada_ejecutaCorrectamente() {
        when(mockAction.getActionType()).thenReturn(ActionType.AI_RESPONSE);
        when(mockAction.execute(any(), any())).thenReturn(ActionResult.success("Respuesta").build());
        actionService.registerAction(mockAction);
        when(intentMappingService.resolveActionType(eq("GREETING"), any(), any())).thenReturn(Optional.of("AI_RESPONSE"));
        when(botCatalogClient.getBotConfig(eq("bot-1"))).thenReturn(Optional.of(BotConfig.builder().build()));

        ActionResult result = actionService.executeAction(intent, context);

        assertThat(result.getSuccess()).isTrue();
        assertThat(result.getMessage()).isEqualTo("Respuesta");
        verify(mockAction).execute(eq(context), any(ActionParams.class));
    }

    @Test
    @DisplayName("executeAction usa AI_RESPONSE como default cuando intent mapping falla")
    void executeAction_intentMappingFalla_usaAiResponse() {
        when(mockAction.getActionType()).thenReturn(ActionType.AI_RESPONSE);
        when(mockAction.execute(any(), any())).thenReturn(ActionResult.success("OK").build());
        actionService.registerAction(mockAction);
        when(intentMappingService.resolveActionType(eq("UNKNOWN"), any(), any())).thenReturn(Optional.empty());
        when(botCatalogClient.getBotConfig(eq("bot-1"))).thenReturn(Optional.empty());
        intent = Intent.builder().name("UNKNOWN").build();

        ActionResult result = actionService.executeAction(intent, context);

        assertThat(result.getSuccess()).isTrue();
        verify(mockAction).execute(any(), any());
    }

    @Test
    @DisplayName("executeActionByType retorna failure cuando acción no registrada")
    void executeActionByType_sinAccion_retornaFailure() {
        ActionResult result = actionService.executeActionByType(ActionType.AI_RESPONSE, context, null);

        assertThat(result.getSuccess()).isFalse();
        assertThat(result.getErrorCode()).isEqualTo("ACTION_NOT_FOUND");
    }

    @Test
    @DisplayName("registerAction registra correctamente")
    void registerAction_registraCorrectamente() {
        when(mockAction.getActionType()).thenReturn(ActionType.AI_RESPONSE);
        when(mockAction.execute(any(), any())).thenReturn(ActionResult.success("OK").build());
        when(intentMappingService.resolveActionType(anyString(), any(), any())).thenReturn(Optional.of("AI_RESPONSE"));
        when(botCatalogClient.getBotConfig(anyString())).thenReturn(Optional.empty());

        actionService.registerAction(mockAction);
        ActionResult result = actionService.executeAction(intent, context);

        assertThat(result.getSuccess()).isTrue();
    }
}
