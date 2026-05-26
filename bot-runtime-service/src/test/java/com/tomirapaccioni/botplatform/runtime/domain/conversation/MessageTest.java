package com.tomirapaccioni.botplatform.runtime.domain.conversation;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Message")
class MessageTest {

    @Test
    @DisplayName("builder crea mensaje correctamente")
    void builder_creaMensaje() {
        Message msg = Message.builder()
                .content("Hola")
                .role(Message.MessageRole.USER)
                .sender("user-1")
                .timestamp(LocalDateTime.now())
                .metadata("{}")
                .build();

        assertThat(msg.getContent()).isEqualTo("Hola");
        assertThat(msg.getRole()).isEqualTo(Message.MessageRole.USER);
        assertThat(msg.getSender()).isEqualTo("user-1");
        assertThat(msg.getTimestamp()).isNotNull();
    }

    @Test
    @DisplayName("MessageRole enum valores")
    void messageRole_enumValores() {
        assertThat(Message.MessageRole.USER.name()).isEqualTo("USER");
        assertThat(Message.MessageRole.ASSISTANT.name()).isEqualTo("ASSISTANT");
        assertThat(Message.MessageRole.SYSTEM.name()).isEqualTo("SYSTEM");
    }
}
