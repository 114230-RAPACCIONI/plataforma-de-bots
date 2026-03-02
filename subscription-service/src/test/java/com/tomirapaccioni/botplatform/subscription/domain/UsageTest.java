package com.tomirapaccioni.botplatform.subscription.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class UsageTest {

    @Test
    void incrementMessageCount_fromZero_incrementsToOne() {
        Usage usage = Usage.builder()
                .messageCount(0)
                .build();
        usage.incrementMessageCount();
        assertThat(usage.getMessageCount()).isEqualTo(1);
    }

    @Test
    void incrementMessageCount_fromFive_incrementsToSix() {
        Usage usage = Usage.builder()
                .messageCount(5)
                .build();
        usage.incrementMessageCount();
        assertThat(usage.getMessageCount()).isEqualTo(6);
    }

    @Test
    void incrementMessageCount_whenNull_treatsAsZero() {
        Usage usage = Usage.builder()
                .messageCount(null)
                .build();
        usage.incrementMessageCount();
        assertThat(usage.getMessageCount()).isEqualTo(1);
    }
}
