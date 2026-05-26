package com.tomirapaccioni.botplatform.runtime.domain.subscription;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Subscription")
class SubscriptionTest {

    @Test
    @DisplayName("isActive retorna true para ACTIVE")
    void isActive_statusActive_retornaTrue() {
        Subscription sub = Subscription.builder().status(SubscriptionStatus.ACTIVE).build();
        assertThat(sub.isActive()).isTrue();
    }

    @Test
    @DisplayName("isActive retorna true para TRIAL")
    void isActive_statusTrial_retornaTrue() {
        Subscription sub = Subscription.builder().status(SubscriptionStatus.TRIAL).build();
        assertThat(sub.isActive()).isTrue();
    }

    @Test
    @DisplayName("isActive retorna false para CANCELLED")
    void isActive_statusCancelled_retornaFalse() {
        Subscription sub = Subscription.builder().status(SubscriptionStatus.CANCELLED).build();
        assertThat(sub.isActive()).isFalse();
    }

    @Test
    @DisplayName("isActive retorna false para EXPIRED")
    void isActive_statusExpired_retornaFalse() {
        Subscription sub = Subscription.builder().status(SubscriptionStatus.EXPIRED).build();
        assertThat(sub.isActive()).isFalse();
    }

    @Test
    @DisplayName("isActive retorna false cuando status null")
    void isActive_statusNull_retornaFalse() {
        Subscription sub = Subscription.builder().build();
        assertThat(sub.isActive()).isFalse();
    }
}
