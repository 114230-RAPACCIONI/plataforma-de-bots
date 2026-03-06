package com.tomirapaccioni.botplatform.subscription.controller.support;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class RecordMessageRequestResolverTest {

    @Nested
    @DisplayName("resolveUserId")
    class ResolveUserId {

        @Test
        void givenParamUserIdNotNull_whenResolve_thenReturnsParam() {
            Long param = 10L;
            Long result = RecordMessageRequestResolver.resolveUserId(param, Map.of("userId", 99), 1L);
            assertThat(result).isEqualTo(10L);
        }

        @Test
        void givenParamNullAndBodyUserIdNumber_whenResolve_thenReturnsBodyUserId() {
            Long result = RecordMessageRequestResolver.resolveUserId(null, Map.of("userId", 42), 1L);
            assertThat(result).isEqualTo(42L);
        }

        @Test
        void givenParamNullAndBodyUserIdLong_whenResolve_thenReturnsBodyUserId() {
            Long result = RecordMessageRequestResolver.resolveUserId(null, Map.of("userId", 100L), 1L);
            assertThat(result).isEqualTo(100L);
        }

        @Test
        void givenParamNullAndBodyUserIdString_whenResolve_thenParsesAndReturns() {
            Long result = RecordMessageRequestResolver.resolveUserId(null, Map.of("userId", "7"), 1L);
            assertThat(result).isEqualTo(7L);
        }

        @Test
        void givenParamNullAndBodyNull_whenResolve_thenReturnsSecurityUserId() {
            Long result = RecordMessageRequestResolver.resolveUserId(null, null, 5L);
            assertThat(result).isEqualTo(5L);
        }

        @Test
        void givenParamNullAndBodyEmpty_whenResolve_thenReturnsSecurityUserId() {
            Long result = RecordMessageRequestResolver.resolveUserId(null, Map.of(), 3L);
            assertThat(result).isEqualTo(3L);
        }

        @Test
        void givenAllNull_whenResolve_thenReturnsNull() {
            Long result = RecordMessageRequestResolver.resolveUserId(null, null, null);
            assertThat(result).isNull();
        }

        @Test
        void givenBodyUserIdInvalidString_whenResolve_thenReturnsNull() {
            Long result = RecordMessageRequestResolver.resolveUserId(null, Map.of("userId", "not-a-number"), 1L);
            assertThat(result).isNull();
        }
    }

    @Nested
    @DisplayName("resolveIdempotencyKey")
    class ResolveIdempotencyKey {

        @Test
        void givenHeaderKeyNonBlank_whenResolve_thenReturnsHeader() {
            String result = RecordMessageRequestResolver.resolveIdempotencyKey("my-key", Map.of("idempotencyKey", "body-key"));
            assertThat(result).isEqualTo("my-key");
        }

        @Test
        void givenHeaderNullAndBodyHasIdempotencyKey_whenResolve_thenReturnsBodyValue() {
            String result = RecordMessageRequestResolver.resolveIdempotencyKey(null, Map.of("idempotencyKey", "body-key"));
            assertThat(result).isEqualTo("body-key");
        }

        @Test
        void givenHeaderBlankAndBodyHasIdempotencyKey_whenResolve_thenReturnsBodyValue() {
            String result = RecordMessageRequestResolver.resolveIdempotencyKey("  ", Map.of("idempotencyKey", "body-key"));
            assertThat(result).isEqualTo("body-key");
        }

        @Test
        void givenBothNull_whenResolve_thenReturnsNull() {
            String result = RecordMessageRequestResolver.resolveIdempotencyKey(null, null);
            assertThat(result).isNull();
        }

        @Test
        void givenBodyIdempotencyKeyNullValue_whenResolve_thenReturnsNull() {
            Map<String, Object> body = new HashMap<>();
            body.put("idempotencyKey", null);
            String result = RecordMessageRequestResolver.resolveIdempotencyKey(null, body);
            assertThat(result).isNull();
        }
    }

    @Nested
    @DisplayName("resolve (full)")
    class Resolve {

        @Test
        void givenParamUserIdAndSecurityUserId_resolvesParamUserId() {
            RecordMessageRequestResolver.Resolved r = RecordMessageRequestResolver.resolve(20L, null, "key1", 1L);
            assertThat(r.getUserId()).isEqualTo(20L);
            assertThat(r.getIdempotencyKey()).isEqualTo("key1");
        }

        @Test
        void givenNoParamAndBodyUserId_resolvesFromBody() {
            RecordMessageRequestResolver.Resolved r = RecordMessageRequestResolver.resolve(
                    null, Map.of("userId", 33, "idempotencyKey", "body-key"), null, 1L);
            assertThat(r.getUserId()).isEqualTo(33L);
            assertThat(r.getIdempotencyKey()).isEqualTo("body-key");
        }

        @Test
        void givenNoParamNoBody_resolvesSecurityUserIdAndNullKey() {
            RecordMessageRequestResolver.Resolved r = RecordMessageRequestResolver.resolve(null, null, null, 7L);
            assertThat(r.getUserId()).isEqualTo(7L);
            assertThat(r.getIdempotencyKey()).isNull();
        }

        @Test
        void givenAllNull_resolvesNullUserId() {
            RecordMessageRequestResolver.Resolved r = RecordMessageRequestResolver.resolve(null, null, null, null);
            assertThat(r.getUserId()).isNull();
            assertThat(r.getIdempotencyKey()).isNull();
        }
    }
}
