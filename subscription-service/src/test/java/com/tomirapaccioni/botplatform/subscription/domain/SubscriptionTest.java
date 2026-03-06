package com.tomirapaccioni.botplatform.subscription.domain;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class SubscriptionTest {

    @Test
    void isActive_whenActive_returnsTrue() {
        Subscription sub = Subscription.builder()
                .status(SubscriptionStatus.ACTIVE)
                .build();
        assertThat(sub.isActive()).isTrue();
    }

    @Test
    void isActive_whenTrial_returnsTrue() {
        Subscription sub = Subscription.builder()
                .status(SubscriptionStatus.TRIAL)
                .build();
        assertThat(sub.isActive()).isTrue();
    }

    @Test
    void isActive_whenCancelled_returnsFalse() {
        Subscription sub = Subscription.builder()
                .status(SubscriptionStatus.CANCELLED)
                .build();
        assertThat(sub.isActive()).isFalse();
    }

    @Test
    void isExpired_whenEndDateInPast_returnsTrue() {
        Subscription sub = Subscription.builder()
                .status(SubscriptionStatus.TRIAL)
                .endDate(LocalDateTime.now().minusDays(1))
                .build();
        assertThat(sub.isExpired()).isTrue();
    }

    @Test
    void isExpired_whenEndDateInFuture_returnsFalse() {
        Subscription sub = Subscription.builder()
                .status(SubscriptionStatus.ACTIVE)
                .endDate(LocalDateTime.now().plusDays(1))
                .build();
        assertThat(sub.isExpired()).isFalse();
    }

    @Test
    void isExpired_whenStatusExpired_returnsTrue() {
        Subscription sub = Subscription.builder()
                .status(SubscriptionStatus.EXPIRED)
                .build();
        assertThat(sub.isExpired()).isTrue();
    }
}
