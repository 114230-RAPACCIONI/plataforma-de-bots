package com.tomirapaccioni.botplatform.gateway.dto;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ApiKeyValidationResult")
class ApiKeyValidationResultTest {

    @Nested
    @DisplayName("builder")
    class Builder {

        @Test
        @DisplayName("construye con userId y botId")
        void withUserIdAndBotId() {
            ApiKeyValidationResult result = ApiKeyValidationResult.builder()
                    .userId(100L)
                    .botId("bot-123")
                    .build();

            assertThat(result.getUserId()).isEqualTo(100L);
            assertThat(result.getBotId()).isEqualTo("bot-123");
            assertThat(result.hasUserId()).isTrue();
            assertThat(result.hasBotId()).isTrue();
        }

        @Test
        @DisplayName("construye con solo userId")
        void withUserIdOnly() {
            ApiKeyValidationResult result = ApiKeyValidationResult.builder()
                    .userId(1L)
                    .botId(null)
                    .build();

            assertThat(result.hasUserId()).isTrue();
            assertThat(result.hasBotId()).isFalse();
        }

        @Test
        @DisplayName("construye con botId vacío")
        void withBlankBotId() {
            ApiKeyValidationResult result = ApiKeyValidationResult.builder()
                    .userId(null)
                    .botId("   ")
                    .build();

            assertThat(result.hasBotId()).isFalse();
        }
    }

    @Nested
    @DisplayName("hasUserId")
    class HasUserId {

        @Test
        @DisplayName("devuelve false cuando userId es null")
        void whenNull_returnsFalse() {
            ApiKeyValidationResult result = ApiKeyValidationResult.builder().userId(null).build();
            assertThat(result.hasUserId()).isFalse();
        }

        @Test
        @DisplayName("devuelve true cuando userId está presente")
        void whenPresent_returnsTrue() {
            ApiKeyValidationResult result = ApiKeyValidationResult.builder().userId(99L).build();
            assertThat(result.hasUserId()).isTrue();
        }
    }

    @Nested
    @DisplayName("hasBotId")
    class HasBotId {

        @Test
        @DisplayName("devuelve false cuando botId es null")
        void whenNull_returnsFalse() {
            ApiKeyValidationResult result = ApiKeyValidationResult.builder().botId(null).build();
            assertThat(result.hasBotId()).isFalse();
        }

        @Test
        @DisplayName("devuelve false cuando botId es blank")
        void whenBlank_returnsFalse() {
            ApiKeyValidationResult result = ApiKeyValidationResult.builder().botId("").build();
            assertThat(result.hasBotId()).isFalse();
        }

        @Test
        @DisplayName("devuelve true cuando botId tiene contenido")
        void whenPresent_returnsTrue() {
            ApiKeyValidationResult result = ApiKeyValidationResult.builder().botId("b1").build();
            assertThat(result.hasBotId()).isTrue();
        }
    }
}
