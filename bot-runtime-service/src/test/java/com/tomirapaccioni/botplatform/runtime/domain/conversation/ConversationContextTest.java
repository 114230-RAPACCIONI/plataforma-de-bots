package com.tomirapaccioni.botplatform.runtime.domain.conversation;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ConversationContext")
class ConversationContextTest {

    @Test
    @DisplayName("addMessage agrega mensaje y actualiza lastActivity")
    void addMessage_agregaYActualizaLastActivity() {
        ConversationContext ctx = ConversationContext.builder()
                .sessionId("s1")
                .botId("b1")
                .userId("u1")
                .startTime(LocalDateTime.now())
                .lastActivity(LocalDateTime.now().minusHours(1))
                .build();
        Message msg = Message.builder()
                .content("Hola")
                .role(Message.MessageRole.USER)
                .timestamp(LocalDateTime.now())
                .build();

        ctx.addMessage(msg);

        assertThat(ctx.getMessages()).contains(msg);
        assertThat(ctx.getLastActivity()).isEqualTo(msg.getTimestamp());
        assertThat(msg.getConversationContext()).isEqualTo(ctx);
    }

    @Test
    @DisplayName("addMessage con messages null inicializa lista")
    void addMessage_messagesNull_inicializaLista() {
        ConversationContext ctx = ConversationContext.builder()
                .sessionId("s1").botId("b1").userId("u1")
                .startTime(LocalDateTime.now()).lastActivity(LocalDateTime.now())
                .messages(null)
                .build();
        Message msg = Message.builder().content("x").role(Message.MessageRole.USER).timestamp(LocalDateTime.now()).build();

        ctx.addMessage(msg);

        assertThat(ctx.getMessages()).hasSize(1);
    }

    @Test
    @DisplayName("getLastMessages retorna últimos N")
    void getLastMessages_retornaUltimosN() {
        ConversationContext ctx = ConversationContext.builder()
                .sessionId("s1").botId("b1").userId("u1")
                .startTime(LocalDateTime.now()).lastActivity(LocalDateTime.now())
                .build();
        for (int i = 0; i < 5; i++) {
            ctx.addMessage(Message.builder().content("m" + i).role(Message.MessageRole.USER).timestamp(LocalDateTime.now()).build());
        }

        List<Message> last = ctx.getLastMessages(2);

        assertThat(last).hasSize(2);
        assertThat(last.get(0).getContent()).isEqualTo("m3");
        assertThat(last.get(1).getContent()).isEqualTo("m4");
    }

    @Test
    @DisplayName("getLastMessages con messages vacío retorna lista vacía")
    void getLastMessages_vacio_retornaVacia() {
        ConversationContext ctx = ConversationContext.builder()
                .sessionId("s1").botId("b1").userId("u1")
                .startTime(LocalDateTime.now()).lastActivity(LocalDateTime.now())
                .build();

        assertThat(ctx.getLastMessages(3)).isEmpty();
    }

    @Test
    @DisplayName("getLastMessages con count mayor al tamaño retorna todos")
    void getLastMessages_countMayor_retornaTodos() {
        ConversationContext ctx = ConversationContext.builder()
                .sessionId("s1").botId("b1").userId("u1")
                .startTime(LocalDateTime.now()).lastActivity(LocalDateTime.now())
                .build();
        ctx.addMessage(Message.builder().content("a").role(Message.MessageRole.USER).timestamp(LocalDateTime.now()).build());

        assertThat(ctx.getLastMessages(10)).hasSize(1);
    }

    @Test
    @DisplayName("setContextVariable y getContextVariable")
    void setContextVariable_getContextVariable() {
        ConversationContext ctx = ConversationContext.builder()
                .sessionId("s1").botId("b1").userId("u1")
                .startTime(LocalDateTime.now()).lastActivity(LocalDateTime.now())
                .build();

        ctx.setContextVariable("key1", "value1");
        ctx.setContextVariable("key2", 42);

        assertThat(ctx.getContextVariable("key1")).isEqualTo("value1");
        assertThat(ctx.getContextVariable("key2")).isEqualTo(42);
        assertThat(ctx.getContextVariable("missing")).isNull();
    }

    @Test
    @DisplayName("getContextVariable con contextVariables null retorna null")
    void getContextVariable_null_retornaNull() {
        ConversationContext ctx = ConversationContext.builder()
                .sessionId("s1").botId("b1").userId("u1")
                .startTime(LocalDateTime.now()).lastActivity(LocalDateTime.now())
                .contextVariables(null)
                .build();

        assertThat(ctx.getContextVariable("x")).isNull();
    }

    @Test
    @DisplayName("setContextVariable con contextVariables null inicializa map")
    void setContextVariable_null_inicializaMap() {
        ConversationContext ctx = ConversationContext.builder()
                .sessionId("s1").botId("b1").userId("u1")
                .startTime(LocalDateTime.now()).lastActivity(LocalDateTime.now())
                .contextVariables(null)
                .build();

        ctx.setContextVariable("k", "v");

        assertThat(ctx.getContextVariable("k")).isEqualTo("v");
    }

    @Test
    @DisplayName("setContextVariable con map no HashMap reemplaza por HashMap")
    void setContextVariable_mapNoHashMap_reemplaza() {
        ConversationContext ctx = ConversationContext.builder()
                .sessionId("s1").botId("b1").userId("u1")
                .startTime(LocalDateTime.now()).lastActivity(LocalDateTime.now())
                .contextVariables(Map.of("a", 1))
                .build();

        ctx.setContextVariable("b", 2);

        assertThat(ctx.getContextVariable("a")).isEqualTo(1);
        assertThat(ctx.getContextVariable("b")).isEqualTo(2);
    }
}
