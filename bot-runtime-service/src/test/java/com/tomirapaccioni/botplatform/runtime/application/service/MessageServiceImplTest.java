package com.tomirapaccioni.botplatform.runtime.application.service;

import com.tomirapaccioni.botplatform.runtime.application.dto.ConversationSummaryDTO;
import com.tomirapaccioni.botplatform.runtime.domain.conversation.ConversationContext;
import com.tomirapaccioni.botplatform.runtime.domain.conversation.Message;
import com.tomirapaccioni.botplatform.runtime.infrastructure.persistence.ConversationContextRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("MessageServiceImpl")
class MessageServiceImplTest {

    @Mock
    private ConversationContextRepository conversationContextRepository;

    @InjectMocks
    private MessageServiceImpl messageService;

    private ConversationContext context;

    @BeforeEach
    void setUp() {
        context = ConversationContext.builder()
                .sessionId("session-1")
                .botId("bot-1")
                .userId("user-1")
                .startTime(LocalDateTime.now())
                .lastActivity(LocalDateTime.now())
                .state("active")
                .build();
    }

    @Test
    @DisplayName("getOrCreateContext retorna existente cuando sessionId existe")
    void getOrCreateContext_existente_retornaContexto() {
        when(conversationContextRepository.findBySessionId("session-1")).thenReturn(Optional.of(context));

        ConversationContext result = messageService.getOrCreateContext("session-1", "bot-1", "user-1");

        assertThat(result).isEqualTo(context);
        assertThat(result.getSessionId()).isEqualTo("session-1");
        verify(conversationContextRepository, never()).save(any());
    }

    @Test
    @DisplayName("getOrCreateContext crea nuevo cuando no existe")
    void getOrCreateContext_noExiste_creaNuevo() {
        when(conversationContextRepository.findBySessionId("session-new")).thenReturn(Optional.empty());
        when(conversationContextRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ConversationContext result = messageService.getOrCreateContext("session-new", "bot-1", "user-1");

        assertThat(result.getSessionId()).isEqualTo("session-new");
        assertThat(result.getBotId()).isEqualTo("bot-1");
        assertThat(result.getUserId()).isEqualTo("user-1");
        verify(conversationContextRepository).save(any());
    }

    @Test
    @DisplayName("getOrCreateContextWithCreated retorna created=false cuando ya existe")
    void getOrCreateContextWithCreated_existente_retornaCreatedFalse() {
        when(conversationContextRepository.findBySessionId("session-1")).thenReturn(Optional.of(context));

        MessageService.GetOrCreateContextResult result = messageService.getOrCreateContextWithCreated("session-1", "bot-1", "user-1");

        assertThat(result.context()).isEqualTo(context);
        assertThat(result.created()).isFalse();
        verify(conversationContextRepository, never()).save(any());
    }

    @Test
    @DisplayName("getOrCreateContextWithCreated retorna created=true cuando crea nuevo")
    void getOrCreateContextWithCreated_nuevo_retornaCreatedTrue() {
        when(conversationContextRepository.findBySessionId("session-new")).thenReturn(Optional.empty());
        when(conversationContextRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        MessageService.GetOrCreateContextResult result = messageService.getOrCreateContextWithCreated("session-new", "bot-1", "user-1");

        assertThat(result.context().getSessionId()).isEqualTo("session-new");
        assertThat(result.created()).isTrue();
        verify(conversationContextRepository).save(any());
    }

    @Test
    @DisplayName("addMessage agrega mensaje y persiste")
    void addMessage_agregaYPersiste() {
        when(conversationContextRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        Message message = Message.builder()
                .content("Hola")
                .role(Message.MessageRole.USER)
                .timestamp(LocalDateTime.now())
                .build();

        messageService.addMessage(context, message);

        assertThat(context.getMessages()).contains(message);
        verify(conversationContextRepository).save(context);
    }

    @Test
    @DisplayName("getContextBySessionId delega al repositorio")
    void getContextBySessionId_delegaAlRepositorio() {
        when(conversationContextRepository.findBySessionId("session-1")).thenReturn(Optional.of(context));

        Optional<ConversationContext> result = messageService.getContextBySessionId("session-1");

        assertThat(result).isPresent();
        assertThat(result.get()).isEqualTo(context);
    }

    @Test
    @DisplayName("getContextBySessionId retorna empty cuando no existe")
    void getContextBySessionId_noExiste_retornaEmpty() {
        when(conversationContextRepository.findBySessionId("session-unknown")).thenReturn(Optional.empty());

        Optional<ConversationContext> result = messageService.getContextBySessionId("session-unknown");

        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("updateContext persiste contexto")
    void updateContext_persiste() {
        when(conversationContextRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        messageService.updateContext(context);

        verify(conversationContextRepository).save(context);
    }

    @Test
    @DisplayName("getLastMessages retorna últimos N mensajes")
    void getLastMessages_retornaUltimosN() {
        context.addMessage(Message.builder().content("1").role(Message.MessageRole.USER).timestamp(LocalDateTime.now()).build());
        context.addMessage(Message.builder().content("2").role(Message.MessageRole.ASSISTANT).timestamp(LocalDateTime.now()).build());
        context.addMessage(Message.builder().content("3").role(Message.MessageRole.USER).timestamp(LocalDateTime.now()).build());

        List<Message> result = messageService.getLastMessages(context, 2);

        assertThat(result).hasSize(2);
        assertThat(result.get(0).getContent()).isEqualTo("2");
        assertThat(result.get(1).getContent()).isEqualTo("3");
    }

    @Test
    @DisplayName("getConversationSummariesByUserId mapea correctamente")
    void getConversationSummariesByUserId_mapeaCorrectamente() {
        when(conversationContextRepository.findByUserIdWithMessages("user-1"))
                .thenReturn(List.of(context));

        List<ConversationSummaryDTO> result = messageService.getConversationSummariesByUserId("user-1");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getSessionId()).isEqualTo("session-1");
        assertThat(result.get(0).getBotId()).isEqualTo("bot-1");
        assertThat(result.get(0).getUserId()).isEqualTo("user-1");
    }
}
