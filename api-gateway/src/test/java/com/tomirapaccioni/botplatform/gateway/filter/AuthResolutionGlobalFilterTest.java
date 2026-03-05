package com.tomirapaccioni.botplatform.gateway.filter;

import com.tomirapaccioni.botplatform.gateway.client.ApiKeyValidationClient;
import com.tomirapaccioni.botplatform.gateway.dto.ApiKeyValidationResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("AuthResolutionGlobalFilter")
class AuthResolutionGlobalFilterTest {

    @Mock
    private ApiKeyValidationClient apiKeyValidationClient;

    @Mock
    private GatewayFilterChain chain;

    private AuthResolutionGlobalFilter filter;
    private final java.util.concurrent.atomic.AtomicReference<ServerWebExchange> capturedExchange = new java.util.concurrent.atomic.AtomicReference<>();

    @BeforeEach
    void setUp() {
        filter = new AuthResolutionGlobalFilter(apiKeyValidationClient, "internal-secret", "http://localhost:8085", "http://localhost:4200");
        lenient().when(chain.filter(any(ServerWebExchange.class))).thenAnswer(inv -> {
            capturedExchange.set(inv.getArgument(0));
            return Mono.empty();
        });
    }

    @Nested
    @DisplayName("sin X-API-Key")
    class WithoutApiKey {

        @Test
        @DisplayName("añade X-Internal-Key y continúa")
        void addsInternalKeyAndContinues() {
            MockServerHttpRequest request = MockServerHttpRequest.get("/api/auth/login").build();
            ServerWebExchange exchange = MockServerWebExchange.from(request);

            filter.filter(exchange, chain).block();

            assertThat(capturedExchange.get()).isNotNull();
            assertThat(capturedExchange.get().getRequest().getHeaders().getFirst("X-Internal-Key")).isEqualTo("internal-secret");
        }

        @Test
        @DisplayName("sin internal key configurado no añade cabecera")
        void whenNoInternalKey_doesNotAddHeader() {
            AuthResolutionGlobalFilter noKeyFilter = new AuthResolutionGlobalFilter(apiKeyValidationClient, "", "http://localhost:8085", "");
            ServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/other"));

            noKeyFilter.filter(exchange, chain).block();

            assertThat(capturedExchange.get().getRequest().getHeaders().getFirst("X-Internal-Key")).isNull();
        }
    }

    @Nested
    @DisplayName("con X-API-Key")
    class WithApiKey {

        @Test
        @DisplayName("valida con el client y añade X-User-Id y X-Bot-Id")
        void validatesAndAddsAuthHeaders() {
            when(apiKeyValidationClient.validate(eq("my-api-key")))
                    .thenReturn(Mono.just(ApiKeyValidationResult.builder().userId(100L).botId("bot-1").build()));

            ServerWebExchange exchange = MockServerWebExchange.from(
                    MockServerHttpRequest.post("/api/bot/message").header("X-API-Key", "my-api-key").build());

            filter.filter(exchange, chain).block();

            assertThat(capturedExchange.get().getRequest().getHeaders().getFirst("X-Internal-Key")).isEqualTo("internal-secret");
            assertThat(capturedExchange.get().getRequest().getHeaders().getFirst("X-User-Id")).isEqualTo("100");
            assertThat(capturedExchange.get().getRequest().getHeaders().getFirst("X-Bot-Id")).isEqualTo("bot-1");
            verify(apiKeyValidationClient).validate("my-api-key");
        }

        @Test
        @DisplayName("cuando api-key-service URL no configurado continúa solo con internal key")
        void whenApiKeyServiceUrlNotConfigured_continuesWithInternalKeyOnly() {
            AuthResolutionGlobalFilter noUrlFilter = new AuthResolutionGlobalFilter(apiKeyValidationClient, "key", "", "");
            ServerWebExchange exchange = MockServerWebExchange.from(
                    MockServerHttpRequest.get("/api/bot/message").header("X-API-Key", "some-key").build());

            noUrlFilter.filter(exchange, chain).block();

            verify(apiKeyValidationClient, never()).validate(any());
            assertThat(capturedExchange.get().getRequest().getHeaders().getFirst("X-Internal-Key")).isEqualTo("key");
        }

        @Test
        @DisplayName("cuando validación falla devuelve 401")
        void whenValidationFails_returns401() {
            when(apiKeyValidationClient.validate(eq("bad-key")))
                    .thenReturn(Mono.error(new RuntimeException("Invalid API Key")));

            ServerWebExchange exchange = MockServerWebExchange.from(
                    MockServerHttpRequest.post("/api/bot/message").header("X-API-Key", "bad-key").build());

            filter.filter(exchange, chain).block();

            assertThat(exchange.getResponse().getStatusCode().value()).isEqualTo(401);
        }

        @Test
        @DisplayName("solo userId sin botId añade solo X-User-Id")
        void onlyUserId_addsOnlyUserIdHeader() {
            when(apiKeyValidationClient.validate(eq("key")))
                    .thenReturn(Mono.just(ApiKeyValidationResult.builder().userId(50L).botId(null).build()));

            ServerWebExchange exchange = MockServerWebExchange.from(
                    MockServerHttpRequest.get("/api/bot/message").header("X-API-Key", "key").build());

            filter.filter(exchange, chain).block();

            assertThat(capturedExchange.get().getRequest().getHeaders().getFirst("X-User-Id")).isEqualTo("50");
            assertThat(capturedExchange.get().getRequest().getHeaders().getFirst("X-Bot-Id")).isNull();
        }
    }

    @Nested
    @DisplayName("getOrder")
    class GetOrder {

        @Test
        @DisplayName("devuelve HIGHEST_PRECEDENCE + 1")
        void returnsOrder() {
            assertThat(filter.getOrder()).isEqualTo(org.springframework.core.Ordered.HIGHEST_PRECEDENCE + 1);
        }
    }
}
