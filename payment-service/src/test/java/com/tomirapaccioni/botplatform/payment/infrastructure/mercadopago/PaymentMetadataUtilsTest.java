package com.tomirapaccioni.botplatform.payment.infrastructure.mercadopago;

import com.tomirapaccioni.botplatform.payment.domain.SubscriptionPlan;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class PaymentMetadataUtilsTest {

    @Test
    void extractUserId_userIdAsLong_returnsLong() {
        Map<String, Object> metadata = Map.of("user_id", 1L, "plan", "STARTER");
        assertThat(PaymentMetadataUtils.extractUserId(metadata)).isEqualTo(1L);
    }

    @Test
    void extractUserId_userIdAsInteger_returnsLong() {
        Map<String, Object> metadata = Map.of("user_id", 42, "plan", "STARTER");
        assertThat(PaymentMetadataUtils.extractUserId(metadata)).isEqualTo(42L);
    }

    @Test
    void extractUserId_userIdAsString_returnsLong() {
        Map<String, Object> metadata = Map.of("user_id", "100", "plan", "STARTER");
        assertThat(PaymentMetadataUtils.extractUserId(metadata)).isEqualTo(100L);
    }

    @Test
    void extractUserId_withoutUserId_returnsNull() {
        Map<String, Object> metadata = Map.of("plan", "STARTER");
        assertThat(PaymentMetadataUtils.extractUserId(metadata)).isNull();
    }

    @Test
    void extractUserId_metadataNull_returnsNull() {
        assertThat(PaymentMetadataUtils.extractUserId(null)).isNull();
    }

    @Test
    void extractUserId_invalidString_returnsNull() {
        Map<String, Object> metadata = Map.of("user_id", "not-a-number");
        assertThat(PaymentMetadataUtils.extractUserId(metadata)).isNull();
    }

    @Test
    void extractPlan_planStarter_returnsStarter() {
        Map<String, Object> metadata = Map.of("user_id", 1L, "plan", "STARTER");
        assertThat(PaymentMetadataUtils.extractPlan(metadata)).isEqualTo(SubscriptionPlan.STARTER);
    }

    @Test
    void extractPlan_withoutPlan_returnsNull() {
        Map<String, Object> metadata = Map.of("user_id", 1L);
        assertThat(PaymentMetadataUtils.extractPlan(metadata)).isNull();
    }

    @Test
    void extractPlan_invalidPlan_returnsNull() {
        Map<String, Object> metadata = Map.of("user_id", 1L, "plan", "INVALID");
        assertThat(PaymentMetadataUtils.extractPlan(metadata)).isNull();
    }

    @Test
    void extractPlan_metadataNull_returnsNull() {
        assertThat(PaymentMetadataUtils.extractPlan(null)).isNull();
    }
}
