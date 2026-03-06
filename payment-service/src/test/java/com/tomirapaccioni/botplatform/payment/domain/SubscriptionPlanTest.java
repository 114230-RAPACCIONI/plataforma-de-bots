package com.tomirapaccioni.botplatform.payment.domain;

import com.tomirapaccioni.botplatform.contracts.SubscriptionPlan;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("SubscriptionPlan")
class SubscriptionPlanTest {

    @Test
    @DisplayName("FREE has price 0")
    void free_hasPriceZero() {
        assertThat(SubscriptionPlan.FREE.getPrice()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    @DisplayName("STARTER has price 29")
    void starter_hasPrice29() {
        assertThat(SubscriptionPlan.STARTER.getPrice()).isEqualByComparingTo(new BigDecimal("29.00"));
    }

    @Test
    @DisplayName("PROFESSIONAL has price 99")
    void professional_hasPrice99() {
        assertThat(SubscriptionPlan.PROFESSIONAL.getPrice()).isEqualByComparingTo(new BigDecimal("99.00"));
    }

    @Test
    @DisplayName("ENTERPRISE has price 299")
    void enterprise_hasPrice299() {
        assertThat(SubscriptionPlan.ENTERPRISE.getPrice()).isEqualByComparingTo(new BigDecimal("299.00"));
    }
}
