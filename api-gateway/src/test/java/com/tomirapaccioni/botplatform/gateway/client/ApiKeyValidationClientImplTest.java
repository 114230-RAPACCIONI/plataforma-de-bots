package com.tomirapaccioni.botplatform.gateway.client;

import com.tomirapaccioni.botplatform.gateway.dto.ApiKeyValidationResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DefaultDataBufferFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.ExchangeFunction;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(MockitoExtension.class)
@DisplayName("ApiKeyValidationClientImpl")
class ApiKeyValidationClientImplTest {

    @Mock
    private WebClient webClient;

    private ApiKeyValidationClientImpl client;

    @BeforeEach
    void setUp() {
        client = new ApiKeyValidationClientImpl(webClient, "secret", "http://localhost:8085");
    }

    @Nested
    @DisplayName("mapToResult (método privado)")
    class MapToResult {

        @Test
        @DisplayName("mapea userId numérico y botId string")
        void mapsUserIdAndBotId() {
            Map<String, Object> body = Map.<String, Object>of("userId", 42, "botId", "bot-abc");

            ApiKeyValidationResult result = ReflectionTestUtils.invokeMethod(client, "mapToResult", body);

            assertThat(result).isNotNull();
            assertThat(result.getUserId()).isEqualTo(42L);
            assertThat(result.getBotId()).isEqualTo("bot-abc");
        }

        @Test
        @DisplayName("acepta userId Long")
        void acceptsLongUserId() {
            Map<String, Object> body = Map.<String, Object>of("userId", Long.valueOf(999L), "botId", "b1");

            ApiKeyValidationResult result = ReflectionTestUtils.invokeMethod(client, "mapToResult", body);

            assertThat(result.getUserId()).isEqualTo(999L);
        }

        @Test
        @DisplayName("userId null cuando no es Number")
        void userIdNullWhenNotNumber() {
            Map<String, Object> body = Map.<String, Object>of("userId", "not-a-number", "botId", "b1");

            ApiKeyValidationResult result = ReflectionTestUtils.invokeMethod(client, "mapToResult", body);

            assertThat(result.getUserId()).isNull();
            assertThat(result.getBotId()).isEqualTo("b1");
        }

        @Test
        @DisplayName("botId null cuando ausente en el body")
        void botIdNullWhenMissing() {
            Map<String, Object> body = Map.<String, Object>of("userId", 1);

            ApiKeyValidationResult result = ReflectionTestUtils.invokeMethod(client, "mapToResult", body);

            assertThat(result.getBotId()).isNull();
            assertThat(result.getUserId()).isEqualTo(1L);
        }

        @Test
        @DisplayName("ambos null cuando body vacío")
        void bothNullWhenEmptyBody() {
            Map<String, Object> body = Map.of();

            ApiKeyValidationResult result = ReflectionTestUtils.invokeMethod(client, "mapToResult", body);

            assertThat(result.getUserId()).isNull();
            assertThat(result.getBotId()).isNull();
        }
    }

    @Nested
    @DisplayName("validate")
    class Validate {

        @Test
        @DisplayName("falla con error cuando apiKeyServiceUrl no está configurado")
        void failsWhenUrlNotConfigured() {
            ApiKeyValidationClientImpl noUrlClient = new ApiKeyValidationClientImpl(webClient, "", "");

            Mono<ApiKeyValidationResult> result = noUrlClient.validate("some-key");

            StepVerifier.create(result)
                    .expectError(IllegalStateException.class)
                    .verify();
        }

        @Test
        @DisplayName("falla cuando url es null (trimmed empty)")
        void failsWhenUrlIsNull() {
            ApiKeyValidationClientImpl nullUrlClient = new ApiKeyValidationClientImpl(webClient, "", null);

            StepVerifier.create(nullUrlClient.validate("key"))
                    .expectError(IllegalStateException.class)
                    .verify();
        }

        @Test
        @DisplayName("devuelve resultado cuando el servicio responde 200 con userId y botId")
        void returnsResultWhenServiceReturns200() {
            String json = "{\"userId\":42,\"botId\":\"bot-xyz\"}";
            DataBuffer buffer = new DefaultDataBufferFactory().wrap(json.getBytes(StandardCharsets.UTF_8));
            ExchangeFunction exchangeFn = req -> {
                ClientResponse res = ClientResponse.create(HttpStatus.OK)
                        .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                        .body(Flux.just(buffer))
                        .build();
                return Mono.just(res);
            };
            WebClient realWebClient = WebClient.builder().exchangeFunction(exchangeFn).build();
            ApiKeyValidationClientImpl clientWithExchange = new ApiKeyValidationClientImpl(realWebClient, "secret", "http://localhost:9999");

            StepVerifier.create(clientWithExchange.validate("any-key"))
                    .expectNextMatches(r -> r.getUserId() == 42L && "bot-xyz".equals(r.getBotId()))
                    .verifyComplete();
        }

        @Test
        @DisplayName("añade X-Internal-Key cuando internalKey está configurado")
        void sendsInternalKeyWhenConfigured() {
            final java.util.concurrent.atomic.AtomicReference<String> capturedInternalKey = new java.util.concurrent.atomic.AtomicReference<>();
            ExchangeFunction exchangeFn = req -> {
                capturedInternalKey.set(req.headers().getFirst("X-Internal-Key"));
                String json = "{\"userId\":1,\"botId\":\"b1\"}";
                DataBuffer buffer = new DefaultDataBufferFactory().wrap(json.getBytes(StandardCharsets.UTF_8));
                ClientResponse res = ClientResponse.create(HttpStatus.OK)
                        .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                        .body(Flux.just(buffer))
                        .build();
                return Mono.just(res);
            };
            WebClient wc = WebClient.builder().exchangeFunction(exchangeFn).build();
            ApiKeyValidationClientImpl clientWithKey = new ApiKeyValidationClientImpl(wc, "my-internal-key", "http://localhost:9999");

            clientWithKey.validate("api-key").block();

            assertThat(capturedInternalKey.get()).isEqualTo("my-internal-key");
        }

        @Test
        @DisplayName("quita trailing slash de apiKeyServiceUrl al construir la URI")
        void trimsTrailingSlashFromUrl() {
            final java.util.concurrent.atomic.AtomicReference<String> capturedUri = new java.util.concurrent.atomic.AtomicReference<>();
            ExchangeFunction exchangeFn = req -> {
                capturedUri.set(req.url().toString());
                String json = "{\"userId\":1}";
                DataBuffer buffer = new DefaultDataBufferFactory().wrap(json.getBytes(StandardCharsets.UTF_8));
                return Mono.just(ClientResponse.create(HttpStatus.OK)
                        .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                        .body(Flux.just(buffer))
                        .build());
            };
            WebClient wc = WebClient.builder().exchangeFunction(exchangeFn).build();
            ApiKeyValidationClientImpl clientSlash = new ApiKeyValidationClientImpl(wc, "", "http://localhost:8085/");
            clientSlash.validate("k").block();

            assertThat(capturedUri.get()).isEqualTo("http://localhost:8085/api/internal/validate");
        }

        @Test
        @DisplayName("propaga error cuando el servicio responde 4xx")
        void propagatesErrorWhenServiceReturns4xx() {
            ExchangeFunction exchangeFn = req -> Mono.just(
                    ClientResponse.create(HttpStatus.UNAUTHORIZED).build());
            WebClient wc = WebClient.builder().exchangeFunction(exchangeFn).build();
            ApiKeyValidationClientImpl client = new ApiKeyValidationClientImpl(wc, "secret", "http://localhost:9999");

            StepVerifier.create(client.validate("bad-key"))
                    .expectError(RuntimeException.class)
                    .verify();
        }

        @Test
        @DisplayName("propaga error cuando el servicio responde 5xx")
        void propagatesErrorWhenServiceReturns5xx() {
            ExchangeFunction exchangeFn = req -> Mono.just(
                    ClientResponse.create(HttpStatus.INTERNAL_SERVER_ERROR).build());
            WebClient wc = WebClient.builder().exchangeFunction(exchangeFn).build();
            ApiKeyValidationClientImpl client = new ApiKeyValidationClientImpl(wc, "secret", "http://localhost:9999");

            StepVerifier.create(client.validate("key"))
                    .expectError(RuntimeException.class)
                    .verify();
        }

        @Test
        @DisplayName("constructor acepta internalKey null y lo normaliza a vacío")
        void constructorAcceptsNullInternalKey() {
            ApiKeyValidationClientImpl clientNullKey = new ApiKeyValidationClientImpl(webClient, null, "http://localhost:8085");
            assertThat(clientNullKey).isNotNull();
        }
    }
}
