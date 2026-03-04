package com.tomirapaccioni.botplatform.subscription.domain;

import com.tomirapaccioni.botplatform.contracts.SubscriptionPlan;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class SubscriptionPlanTest {

    @Test
    void getPrice_returnsCorrectValues() {
        assertThat(SubscriptionPlan.FREE.getPrice()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(SubscriptionPlan.STARTER.getPrice()).isEqualByComparingTo("29.00");
        assertThat(SubscriptionPlan.PROFESSIONAL.getPrice()).isEqualByComparingTo("99.00");
        assertThat(SubscriptionPlan.ENTERPRISE.getPrice()).isEqualByComparingTo("299.00");
    }

    @Test
    void getBotLimit_returnsCorrectValues() {
        assertThat(SubscriptionPlan.FREE.getBotLimit()).isEqualTo(1);
        assertThat(SubscriptionPlan.STARTER.getBotLimit()).isEqualTo(3);
        assertThat(SubscriptionPlan.PROFESSIONAL.getBotLimit()).isEqualTo(10);
        assertThat(SubscriptionPlan.ENTERPRISE.getBotLimit()).isEqualTo(-1);
    }

    @Test
    void getMessageLimit_returnsCorrectValues() {
        assertThat(SubscriptionPlan.FREE.getMessageLimit()).isEqualTo(100);
        assertThat(SubscriptionPlan.STARTER.getMessageLimit()).isEqualTo(1000);
        assertThat(SubscriptionPlan.PROFESSIONAL.getMessageLimit()).isEqualTo(10000);
        assertThat(SubscriptionPlan.ENTERPRISE.getMessageLimit()).isEqualTo(-1);
    }
}
