package com.tomirapaccioni.botplatform.runtime.application.util;

import com.tomirapaccioni.botplatform.contracts.SubscriptionPlan;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("PlanLimits")
class PlanLimitsTest {

    @ParameterizedTest
    @EnumSource(SubscriptionPlan.class)
    @DisplayName("getMessageLimit retorna valor válido para cada plan")
    void getMessageLimit_paraCadaPlan_retornaValorValido(SubscriptionPlan plan) {
        // When
        int limit = PlanLimits.getMessageLimit(plan);

        // Then
        assertThat(limit).isNotZero();
    }

    @Test
    @DisplayName("getMessageLimit con plan null retorna 100")
    void getMessageLimit_conPlanNull_retorna100() {
        // When
        int limit = PlanLimits.getMessageLimit(null);

        // Then
        assertThat(limit).isEqualTo(100);
    }

    @Test
    @DisplayName("getMessageLimit FREE retorna 100")
    void getMessageLimit_free_retorna100() {
        // When
        int limit = PlanLimits.getMessageLimit(SubscriptionPlan.FREE);

        // Then
        assertThat(limit).isEqualTo(100);
    }

    @Test
    @DisplayName("getMessageLimit STARTER retorna 1000")
    void getMessageLimit_starter_retorna1000() {
        // When
        int limit = PlanLimits.getMessageLimit(SubscriptionPlan.STARTER);

        // Then
        assertThat(limit).isEqualTo(1000);
    }

    @Test
    @DisplayName("getMessageLimit PROFESSIONAL retorna 10000")
    void getMessageLimit_professional_retorna10000() {
        // When
        int limit = PlanLimits.getMessageLimit(SubscriptionPlan.PROFESSIONAL);

        // Then
        assertThat(limit).isEqualTo(10000);
    }

    @Test
    @DisplayName("getMessageLimit ENTERPRISE retorna -1 (ilimitado)")
    void getMessageLimit_enterprise_retornaIlimitado() {
        // When
        int limit = PlanLimits.getMessageLimit(SubscriptionPlan.ENTERPRISE);

        // Then
        assertThat(limit).isEqualTo(-1);
    }
}
