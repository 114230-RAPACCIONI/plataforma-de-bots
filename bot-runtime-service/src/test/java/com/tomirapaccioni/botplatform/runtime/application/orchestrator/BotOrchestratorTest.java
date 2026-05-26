package com.tomirapaccioni.botplatform.runtime.application.orchestrator;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tomirapaccioni.botplatform.runtime.application.dto.BotRequestDTO;
import com.tomirapaccioni.botplatform.runtime.application.dto.BotResponseDTO;
import com.tomirapaccioni.botplatform.runtime.application.port.SecurityContextProvider;
import com.tomirapaccioni.botplatform.runtime.application.service.ActionService;
import com.tomirapaccioni.botplatform.runtime.application.service.MessageService;
import com.tomirapaccioni.botplatform.runtime.domain.action.ActionResult;
import com.tomirapaccioni.botplatform.runtime.domain.bot.Bot;
import com.tomirapaccioni.botplatform.runtime.domain.conversation.ConversationContext;
import com.tomirapaccioni.botplatform.runtime.domain.conversation.Message;
import com.tomirapaccioni.botplatform.runtime.domain.intent.Intent;
import com.tomirapaccioni.botplatform.runtime.domain.intent.IntentResult;
import com.tomirapaccioni.botplatform.runtime.domain.subscription.Subscription;
import com.tomirapaccioni.botplatform.contracts.SubscriptionPlan;
import com.tomirapaccioni.botplatform.runtime.domain.subscription.SubscriptionStatus;
import com.tomirapaccioni.botplatform.events.EventType;
import com.tomirapaccioni.botplatform.runtime.application.port.PlatformEventPublisher;
import com.tomirapaccioni.botplatform.runtime.infrastructure.ai.OpenAIClient;
import com.tomirapaccioni.botplatform.runtime.infrastructure.ai.dto.IntentDetectionDTO;
import com.tomirapaccioni.botplatform.runtime.infrastructure.integration.BotCatalogClient;
import com.tomirapaccioni.botplatform.runtime.infrastructure.integration.SubscriptionClient;
import com.tomirapaccioni.botplatform.runtime.infrastructure.integration.WebhookClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("BotOrchestrator")
class BotOrchestratorTest {

    @Mock
    private BotCatalogClient botCatalogClient;
    @Mock
    private SubscriptionClient subscriptionClient;
    @Mock
    private WebhookClient webhookClient;
    @Mock
    private PlatformEventPublisher platformEventPublisher;
    @Mock
    private MessageService messageService;
    @Mock
    private ActionService actionService;
    @Mock
    private OpenAIClient openAIClient;
    @Mock
    private SecurityContextProvider securityContextProvider;

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @InjectMocks
    private BotOrchestrator botOrchestrator;

    private BotRequestDTO validRequest;

    @BeforeEach
    void setUp() {
        validRequest = BotRequestDTO.builder()
                .botId("bot-1")
                .userId("user-1")
                .message("Hola")
                .sessionId("session-123")
                .build();
    }

    @Nested
    @DisplayName("validateAuthorization")
    class ValidateAuthorization {

        @Test
        @DisplayName("retorna error cuando userId es null")
        void cuandoUserIdNull_retornaError() {
            when(securityContextProvider.getCurrentUserId()).thenReturn(null);

            var result = botOrchestrator.validateAuthorization("session-1");

            assertThat(result).isPresent();
            assertThat(result.get().getSuccess()).isFalse();
            assertThat(result.get().getErrorCode()).isEqualTo("UNAUTHORIZED");
        }

        @Test
        @DisplayName("retorna empty cuando userId existe")
        void cuandoUserIdExiste_retornaEmpty() {
            when(securityContextProvider.getCurrentUserId()).thenReturn(1L);

            var result = botOrchestrator.validateAuthorization("session-1");

            assertThat(result).isEmpty();
        }
    }

    @Nested
    @DisplayName("validateBotActive")
    class ValidateBotActive {

        @Test
        @DisplayName("retorna error cuando bot no está activo")
        void cuandoBotInactivo_retornaError() {
            when(botCatalogClient.isBotActive("bot-1")).thenReturn(false);

            var result = botOrchestrator.validateBotActive("bot-1", "session-1");

            assertThat(result).isPresent();
            assertThat(result.get().getErrorCode()).isEqualTo("BOT_NOT_FOUND");
        }

        @Test
        @DisplayName("retorna empty cuando bot está activo")
        void cuandoBotActivo_retornaEmpty() {
            when(botCatalogClient.isBotActive("bot-1")).thenReturn(true);

            var result = botOrchestrator.validateBotActive("bot-1", "session-1");

            assertThat(result).isEmpty();
        }
    }

    @Nested
    @DisplayName("validateSubscription")
    class ValidateSubscription {

        @Test
        @DisplayName("retorna error cuando no hay suscripción")
        void cuandoSinSuscripcion_retornaError() {
            var result = botOrchestrator.validateSubscription(Optional.empty(), "session-1");

            assertThat(result).isPresent();
            assertThat(result.get().getErrorCode()).isEqualTo("SUBSCRIPTION_REQUIRED");
        }

        @Test
        @DisplayName("retorna empty cuando hay suscripción")
        void cuandoConSuscripcion_retornaEmpty() {
            Subscription sub = Subscription.builder().plan(SubscriptionPlan.FREE).status(SubscriptionStatus.ACTIVE).build();
            var result = botOrchestrator.validateSubscription(Optional.of(sub), "session-1");

            assertThat(result).isEmpty();
        }
    }

    @Nested
    @DisplayName("validateBotAccess")
    class ValidateBotAccess {

        @Test
        @DisplayName("retorna error cuando usuario no tiene acceso al bot")
        void cuandoUsuarioSinAcceso_retornaError() {
            when(securityContextProvider.getCurrentUserId()).thenReturn(1L);
            Bot bot = Bot.builder().id("bot-1").userId(999L).build();

            var result = botOrchestrator.validateBotAccess(Optional.of(bot), "session-1");

            assertThat(result).isPresent();
            assertThat(result.get().getErrorCode()).isEqualTo("FORBIDDEN");
        }

        @Test
        @DisplayName("retorna empty cuando usuario tiene acceso")
        void cuandoUsuarioConAcceso_retornaEmpty() {
            when(securityContextProvider.getCurrentUserId()).thenReturn(1L);
            Bot bot = Bot.builder().id("bot-1").userId(1L).build();

            var result = botOrchestrator.validateBotAccess(Optional.of(bot), "session-1");

            assertThat(result).isEmpty();
        }

        @Test
        @DisplayName("retorna empty cuando bot no existe")
        void cuandoBotNoExiste_retornaEmpty() {
            var result = botOrchestrator.validateBotAccess(Optional.empty(), "session-1");

            assertThat(result).isEmpty();
        }
    }

    @Nested
    @DisplayName("validateBotLimit")
    class ValidateBotLimit {

        @Test
        @DisplayName("retorna error cuando límite excedido y bot no existe")
        void cuandoLimiteExcedidoYBotNoExiste_retornaError() {
            when(securityContextProvider.getCurrentUserId()).thenReturn(1L);
            List<Bot> userBots = List.of(Bot.builder().id("b1").build());
            when(subscriptionClient.canCreateBot(1L, 1)).thenReturn(false);

            var result = botOrchestrator.validateBotLimit(Optional.empty(), userBots, "session-1");

            assertThat(result).isPresent();
            assertThat(result.get().getErrorCode()).isEqualTo("BOT_LIMIT_EXCEEDED");
        }

        @Test
        @DisplayName("retorna empty cuando bot ya existe")
        void cuandoBotExiste_retornaEmpty() {
            when(securityContextProvider.getCurrentUserId()).thenReturn(1L);
            when(subscriptionClient.canCreateBot(1L, 1)).thenReturn(false);
            Bot bot = Bot.builder().id("bot-1").build();

            var result = botOrchestrator.validateBotLimit(Optional.of(bot), List.of(bot), "session-1");

            assertThat(result).isEmpty();
        }
    }

    @Nested
    @DisplayName("validateMessageLimit")
    class ValidateMessageLimit {

        @Test
        @DisplayName("retorna error cuando límite de mensajes excedido")
        void cuandoLimiteExcedido_retornaError() {
            when(securityContextProvider.getCurrentUserId()).thenReturn(1L);
            when(subscriptionClient.canProcessMessage(1L)).thenReturn(false);
            Subscription sub = Subscription.builder().plan(SubscriptionPlan.FREE).build();

            var result = botOrchestrator.validateMessageLimit(sub, "session-1");

            assertThat(result).isPresent();
            assertThat(result.get().getErrorCode()).isEqualTo("MESSAGE_LIMIT_EXCEEDED");
        }

        @Test
        @DisplayName("retorna empty cuando puede procesar mensajes")
        void cuandoPuedeProcesar_retornaEmpty() {
            when(securityContextProvider.getCurrentUserId()).thenReturn(1L);
            when(subscriptionClient.canProcessMessage(1L)).thenReturn(true);
            Subscription sub = Subscription.builder().plan(SubscriptionPlan.FREE).build();

            var result = botOrchestrator.validateMessageLimit(sub, "session-1");

            assertThat(result).isEmpty();
        }
    }

    @Nested
    @DisplayName("processMessage - flujo completo")
    class ProcessMessageFlow {

        @Test
        @DisplayName("retorna UNAUTHORIZED cuando no hay usuario")
        void sinUsuario_retornaUnauthorized() {
            when(securityContextProvider.getCurrentUserId()).thenReturn(null);

            BotResponseDTO response = botOrchestrator.processMessage(validRequest);

            assertThat(response.getSuccess()).isFalse();
            assertThat(response.getErrorCode()).isEqualTo("UNAUTHORIZED");
            verify(botCatalogClient, never()).isBotActive(any());
        }

        @Test
        @DisplayName("retorna BOT_NOT_FOUND cuando bot no activo")
        void botInactivo_retornaBotNotFound() {
            when(securityContextProvider.getCurrentUserId()).thenReturn(1L);
            when(botCatalogClient.isBotActive("bot-1")).thenReturn(false);

            BotResponseDTO response = botOrchestrator.processMessage(validRequest);

            assertThat(response.getSuccess()).isFalse();
            assertThat(response.getErrorCode()).isEqualTo("BOT_NOT_FOUND");
        }

        @Test
        @DisplayName("retorna SUBSCRIPTION_REQUIRED cuando no hay suscripción")
        void sinSuscripcion_retornaSubscriptionRequired() {
            when(securityContextProvider.getCurrentUserId()).thenReturn(1L);
            when(botCatalogClient.isBotActive("bot-1")).thenReturn(true);
            when(subscriptionClient.getActiveSubscription(1L)).thenReturn(Optional.empty());

            BotResponseDTO response = botOrchestrator.processMessage(validRequest);

            assertThat(response.getSuccess()).isFalse();
            assertThat(response.getErrorCode()).isEqualTo("SUBSCRIPTION_REQUIRED");
        }

        @Test
        @DisplayName("retorna INTENT_DETECTION_FAILED cuando falla detección de intención")
        void fallaIntentDeteccion_retornaError() {
            setupValidPreconditions();
            ConversationContext context = buildConversationContext();
            when(messageService.getOrCreateContextWithCreated(eq("session-123"), eq("bot-1"), eq("user-1")))
                    .thenReturn(new MessageService.GetOrCreateContextResult(context, false));
            when(openAIClient.detectIntent(anyString(), any())).thenThrow(new RuntimeException("Intent error"));

            BotResponseDTO response = botOrchestrator.processMessage(validRequest);

            assertThat(response.getSuccess()).isFalse();
            assertThat(response.getErrorCode()).isEqualTo("INTENT_DETECTION_FAILED");
        }

        @Test
        @DisplayName("procesa mensaje correctamente y retorna respuesta exitosa")
        void flujoCorrecto_retornaExito() {
            setupValidPreconditions();
            ConversationContext context = buildConversationContext();
            Intent intent = Intent.builder().name("GREETING").build();
            IntentResult intentResult = IntentResult.success(intent, "AI");
            ActionResult actionResult = ActionResult.success("Hola, ¿en qué puedo ayudarte?").build();

            when(messageService.getOrCreateContextWithCreated(eq("session-123"), eq("bot-1"), eq("user-1")))
                    .thenReturn(new MessageService.GetOrCreateContextResult(context, true));
            when(openAIClient.detectIntent(eq("Hola"), any())).thenReturn(
                    IntentDetectionDTO.builder().intentName("GREETING").confidence(0.9).entitiesJson("{}").detectionMethod("AI").build());
            when(actionService.executeAction(any(), any())).thenReturn(actionResult);

            BotResponseDTO response = botOrchestrator.processMessage(validRequest);

            assertThat(response.getSuccess()).isTrue();
            assertThat(response.getMessage()).isEqualTo("Hola, ¿en qué puedo ayudarte?");
            assertThat(response.getSessionId()).isEqualTo("session-123");
            verify(messageService, times(2)).addMessage(any(), any());
            verify(subscriptionClient).recordMessage(eq(1L), anyString());
            ArgumentCaptor<Map<String, Object>> payloadCaptor = ArgumentCaptor.forClass(Map.class);
            verify(webhookClient).dispatch(eq(1L), eq("message_processed"), payloadCaptor.capture());
            Map<String, Object> payload = payloadCaptor.getValue();
            assertThat(payload).containsKeys("botId", "sessionId", "userId", "conversationId", "channel", "external_contact_id");
            assertThat(payload.get("channel")).isEqualTo("api");
            assertThat(payload.get("external_contact_id")).isEqualTo("session-123");
            verify(platformEventPublisher).publish(eq(EventType.CONVERSATION_CREATED), eq(1L), argThat(m ->
                    "bot-1".equals(m.get("botId")) && "api".equals(m.get("channel")) && "session-123".equals(m.get("externalContactId"))));
            verify(platformEventPublisher).publish(eq(EventType.MESSAGE_RECEIVED), eq(1L), any());
            verify(platformEventPublisher).publish(eq(EventType.MESSAGE_RESPONDED), eq(1L), argThat(m ->
                    "GREETING".equals(m.get("intent")) && Boolean.TRUE.equals(m.get("success"))));
        }

        private void setupValidPreconditions() {
            when(securityContextProvider.getCurrentUserId()).thenReturn(1L);
            when(botCatalogClient.isBotActive("bot-1")).thenReturn(true);
            when(subscriptionClient.getActiveSubscription(1L)).thenReturn(
                    Optional.of(Subscription.builder().plan(SubscriptionPlan.FREE).status(SubscriptionStatus.ACTIVE).build()));
            when(botCatalogClient.getBotById("bot-1")).thenReturn(Optional.of(Bot.builder().id("bot-1").userId(1L).build()));
            when(botCatalogClient.getBotsByUserId(1L)).thenReturn(List.of());
            when(subscriptionClient.canCreateBot(1L, 0)).thenReturn(true);
            when(subscriptionClient.canProcessMessage(1L)).thenReturn(true);
        }

        private ConversationContext buildConversationContext() {
            return ConversationContext.builder()
                    .sessionId("session-123")
                    .botId("bot-1")
                    .userId("user-1")
                    .startTime(LocalDateTime.now())
                    .lastActivity(LocalDateTime.now())
                    .state("active")
                    .build();
        }
    }

    @Nested
    @DisplayName("detectIntent")
    class DetectIntent {

        @Test
        @DisplayName("mapea correctamente DTO a IntentResult")
        void mapeaDtoCorrectamente() {
            ConversationContext context = ConversationContext.builder().sessionId("s1").build();
            IntentDetectionDTO dto = IntentDetectionDTO.builder()
                    .intentName("GREETING")
                    .confidence(0.95)
                    .description("Saludo")
                    .entitiesJson("{}")
                    .detectionMethod("AI")
                    .build();
            when(openAIClient.detectIntent("Hola", context)).thenReturn(dto);

            IntentResult result = botOrchestrator.detectIntent(context, "Hola");

            assertThat(result.getSuccess()).isTrue();
            assertThat(result.getPrimaryIntent().getName()).isEqualTo("GREETING");
            assertThat(result.getPrimaryIntent().getConfidence()).isEqualTo(0.95);
        }

        @Test
        @DisplayName("retorna failure cuando OpenAIClient lanza excepción")
        void cuandoExcepcion_retornaFailure() {
            when(openAIClient.detectIntent(anyString(), any())).thenThrow(new RuntimeException("API error"));

            IntentResult result = botOrchestrator.detectIntent(
                    ConversationContext.builder().build(), "Hola");

            assertThat(result.getSuccess()).isFalse();
            assertThat(result.getErrorMessage()).contains("Error al detectar intención");
        }
    }
}
