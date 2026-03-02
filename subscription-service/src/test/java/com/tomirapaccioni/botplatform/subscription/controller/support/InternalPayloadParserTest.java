package com.tomirapaccioni.botplatform.subscription.controller.support;

import com.tomirapaccioni.botplatform.subscription.domain.SubscriptionPlan;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class InternalPayloadParserTest {

    @Nested
    @DisplayName("parseUserId")
    class ParseUserId {

        @Test
        void givenNumber_whenParse_thenReturnsLong() {
            assertThat(InternalPayloadParser.parseUserId(42)).isEqualTo(42L);
            assertThat(InternalPayloadParser.parseUserId(100L)).isEqualTo(100L);
        }

        @Test
        void givenStringNumber_whenParse_thenReturnsLong() {
            assertThat(InternalPayloadParser.parseUserId("7")).isEqualTo(7L);
        }

        @Test
        void givenNull_whenParse_thenReturnsNull() {
            assertThat(InternalPayloadParser.parseUserId(null)).isNull();
        }

        @Test
        void givenInvalidString_whenParse_thenReturnsNull() {
            assertThat(InternalPayloadParser.parseUserId("abc")).isNull();
        }
    }

    @Nested
    @DisplayName("parsePlan")
    class ParsePlan {

        @Test
        void givenValidPlanString_whenParse_thenReturnsPlan() {
            assertThat(InternalPayloadParser.parsePlan("STARTER")).isEqualTo(SubscriptionPlan.STARTER);
            assertThat(InternalPayloadParser.parsePlan("FREE")).isEqualTo(SubscriptionPlan.FREE);
        }

        @Test
        void givenNull_whenParse_thenReturnsNull() {
            assertThat(InternalPayloadParser.parsePlan(null)).isNull();
        }

        @Test
        void givenInvalidPlan_whenParse_thenReturnsNull() {
            assertThat(InternalPayloadParser.parsePlan("INVALID")).isNull();
        }
    }

    @Nested
    @DisplayName("parseExternalId")
    class ParseExternalId {

        @Test
        void givenNonNull_whenParse_thenReturnsString() {
            assertThat(InternalPayloadParser.parseExternalId("ext-123")).isEqualTo("ext-123");
            assertThat(InternalPayloadParser.parseExternalId(999)).isEqualTo("999");
        }

        @Test
        void givenNull_whenParse_thenReturnsNull() {
            assertThat(InternalPayloadParser.parseExternalId(null)).isNull();
        }
    }

    @Nested
    @DisplayName("parsePaymentApproved")
    class ParsePaymentApproved {

        @Test
        void givenValidBody_whenParse_thenReturnsPayload() {
            Map<String, Object> body = Map.of(
                    "userId", 1L,
                    "plan", "PROFESSIONAL",
                    "externalPaymentId", "mp-456"
            );
            InternalPayloadParser.PaymentApprovedPayload p = InternalPayloadParser.parsePaymentApproved(body);
            assertThat(p).isNotNull();
            assertThat(p.getUserId()).isEqualTo(1L);
            assertThat(p.getPlan()).isEqualTo(SubscriptionPlan.PROFESSIONAL);
            assertThat(p.getExternalPaymentId()).isEqualTo("mp-456");
        }

        @Test
        void givenNullUserId_whenParse_thenReturnsNull() {
            Map<String, Object> body = Map.of("plan", "STARTER");
            assertThat(InternalPayloadParser.parsePaymentApproved(body)).isNull();
        }

        @Test
        void givenNullPlan_whenParse_thenReturnsNull() {
            Map<String, Object> body = Map.of("userId", 1);
            assertThat(InternalPayloadParser.parsePaymentApproved(body)).isNull();
        }

        @Test
        void givenNullBody_whenParse_thenReturnsNull() {
            assertThat(InternalPayloadParser.parsePaymentApproved(null)).isNull();
        }

        @Test
        void givenUserIdAsString_whenParse_thenReturnsPayload() {
            Map<String, Object> body = Map.of("userId", "5", "plan", "FREE");
            InternalPayloadParser.PaymentApprovedPayload p = InternalPayloadParser.parsePaymentApproved(body);
            assertThat(p).isNotNull();
            assertThat(p.getUserId()).isEqualTo(5L);
            assertThat(p.getPlan()).isEqualTo(SubscriptionPlan.FREE);
        }
    }

    @Nested
    @DisplayName("parsePaymentFailed")
    class ParsePaymentFailed {

        @Test
        void givenValidBody_whenParse_thenReturnsPayload() {
            Map<String, Object> body = Map.of("userId", 2L, "externalPaymentId", "fail-1");
            InternalPayloadParser.UserIdPayload p = InternalPayloadParser.parsePaymentFailed(body);
            assertThat(p).isNotNull();
            assertThat(p.getUserId()).isEqualTo(2L);
            assertThat(p.getExternalPaymentId()).isEqualTo("fail-1");
        }

        @Test
        void givenNullUserId_whenParse_thenReturnsNull() {
            assertThat(InternalPayloadParser.parsePaymentFailed(Map.of())).isNull();
            assertThat(InternalPayloadParser.parsePaymentFailed(Map.of("other", "x"))).isNull();
        }

        @Test
        void givenNullBody_whenParse_thenReturnsNull() {
            assertThat(InternalPayloadParser.parsePaymentFailed(null)).isNull();
        }
    }

    @Nested
    @DisplayName("parseCreateInitial")
    class ParseCreateInitial {

        @Test
        void givenValidBody_whenParse_thenReturnsUserId() {
            assertThat(InternalPayloadParser.parseCreateInitial(Map.of("userId", 10))).isEqualTo(10L);
            assertThat(InternalPayloadParser.parseCreateInitial(Map.of("userId", "20"))).isEqualTo(20L);
        }

        @Test
        void givenNullBody_whenParse_thenReturnsNull() {
            assertThat(InternalPayloadParser.parseCreateInitial(null)).isNull();
        }

        @Test
        void givenBodyWithoutUserId_whenParse_thenReturnsNull() {
            assertThat(InternalPayloadParser.parseCreateInitial(Map.of())).isNull();
        }
    }
}
