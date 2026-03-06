package com.tomirapaccioni.botplatform.gateway.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.nio.charset.StandardCharsets;

import org.springframework.core.io.buffer.DataBufferUtils;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("GatewayResponseUtils")
class GatewayResponseUtilsTest {

    @Nested
    @DisplayName("escapeJson")
    class EscapeJson {

        @Test
        @DisplayName("devuelve cadena vacía cuando el argumento es null")
        void whenNull_returnsEmpty() {
            assertThat(GatewayResponseUtils.escapeJson(null)).isEmpty();
        }

        @Test
        @DisplayName("devuelve cadena vacía cuando el argumento es vacío")
        void whenEmpty_returnsEmpty() {
            assertThat(GatewayResponseUtils.escapeJson("")).isEmpty();
        }

        @Test
        @DisplayName("escapa comillas dobles")
        void whenContainsDoubleQuote_escapes() {
            assertThat(GatewayResponseUtils.escapeJson("say \"hello\"")).isEqualTo("say \\\"hello\\\"");
        }

        @Test
        @DisplayName("escapa backslash")
        void whenContainsBackslash_escapes() {
            assertThat(GatewayResponseUtils.escapeJson("path\\to")).isEqualTo("path\\\\to");
        }

        @Test
        @DisplayName("no modifica cadena sin caracteres especiales")
        void whenNoSpecialChars_returnsSame() {
            assertThat(GatewayResponseUtils.escapeJson("hello")).isEqualTo("hello");
        }

        @Test
        @DisplayName("escapa mezcla de comillas y backslash")
        void whenMixed_escapesAll() {
            assertThat(GatewayResponseUtils.escapeJson("\\\"")).isEqualTo("\\\\\\\"");
        }
    }

    @Nested
    @DisplayName("writeJsonError")
    class WriteJsonError {

        @Test
        @DisplayName("establece status y escribe cuerpo JSON con error y message")
        void setsStatusAndWritesBody() {
            MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/test"));

            Mono<Void> result = GatewayResponseUtils.writeJsonError(
                    exchange, HttpStatus.BAD_REQUEST, "BAD_REQUEST", "Invalid input");

            StepVerifier.create(result).verifyComplete();

            assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(exchange.getResponse().getHeaders().getContentType().toString()).contains("application/json");

            String body = DataBufferUtils.join(exchange.getResponse().getBody())
                    .map(db -> {
                        byte[] bytes = new byte[db.readableByteCount()];
                        db.read(bytes);
                        return new String(bytes, StandardCharsets.UTF_8);
                    })
                    .block();
            assertThat(body).contains("\"error\":\"BAD_REQUEST\"");
            assertThat(body).contains("\"message\":\"Invalid input\"");
        }

        @Test
        @DisplayName("escapa el mensaje en el JSON")
        void escapesMessageInJson() {
            MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/test"));

            GatewayResponseUtils.writeJsonError(exchange, HttpStatus.UNAUTHORIZED, "UNAUTH", "Say \"hi\"")
                    .block();

            String body = DataBufferUtils.join(exchange.getResponse().getBody())
                    .map(db -> {
                        byte[] bytes = new byte[db.readableByteCount()];
                        db.read(bytes);
                        return new String(bytes, StandardCharsets.UTF_8);
                    })
                    .block();
            assertThat(body).contains("Say \\\"hi\\\"");
        }
    }
}
