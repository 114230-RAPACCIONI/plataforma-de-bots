package com.tomirapaccioni.botplatform.crm.listener;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.tomirapaccioni.botplatform.crm.application.dto.ContactResponse;
import com.tomirapaccioni.botplatform.crm.application.service.ContactApplicationService;
import com.tomirapaccioni.botplatform.events.EventPayloadKeys;
import com.tomirapaccioni.botplatform.events.PlatformEventEnvelope;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ConversationCreatedConsumerTest {

    @Mock
    private ContactApplicationService contactApplicationService;

    private ObjectMapper objectMapper;
    private ConversationCreatedConsumer consumer;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        consumer = new ConversationCreatedConsumer(contactApplicationService, objectMapper);
    }

    @Test
    @DisplayName("GIVEN conversation.created válido THEN getOrCreateContact y linkConversation se llaman")
    void whenValidEnvelope_thenResolvesContactAndLinksConversation() throws Exception {
        when(contactApplicationService.getOrCreateContact(any())).thenReturn(
                ContactResponse.builder().id(10L).userId(1L).build());
        String json = objectMapper.writeValueAsString(PlatformEventEnvelope.builder()
                .eventId("e1")
                .eventType("conversation.created")
                .userId(1L)
                .payload(Map.of(
                        EventPayloadKeys.BOT_ID, "bot-1",
                        EventPayloadKeys.CONVERSATION_CONTEXT_ID, "conv-99",
                        EventPayloadKeys.CHANNEL, "api",
                        EventPayloadKeys.EXTERNAL_CONTACT_ID, "session-abc"))
                .build());

        consumer.handleConversationCreated(json);

        ArgumentCaptor<com.tomirapaccioni.botplatform.crm.application.dto.ResolveContactRequest> resolveCaptor =
                ArgumentCaptor.forClass(com.tomirapaccioni.botplatform.crm.application.dto.ResolveContactRequest.class);
        verify(contactApplicationService).getOrCreateContact(resolveCaptor.capture());
        assertThat(resolveCaptor.getValue().getUserId()).isEqualTo(1L);
        assertThat(resolveCaptor.getValue().getBotId()).isEqualTo("bot-1");
        assertThat(resolveCaptor.getValue().getChannel()).isEqualTo("api");
        assertThat(resolveCaptor.getValue().getExternalId()).isEqualTo("session-abc");

        ArgumentCaptor<com.tomirapaccioni.botplatform.crm.application.dto.LinkConversationRequest> linkCaptor =
                ArgumentCaptor.forClass(com.tomirapaccioni.botplatform.crm.application.dto.LinkConversationRequest.class);
        verify(contactApplicationService).linkConversation(linkCaptor.capture());
        assertThat(linkCaptor.getValue().getContactId()).isEqualTo(10L);
        assertThat(linkCaptor.getValue().getConversationId()).isEqualTo("conv-99");
        assertThat(linkCaptor.getValue().getBotId()).isEqualTo("bot-1");
        assertThat(linkCaptor.getValue().getChannel()).isEqualTo("api");
    }

    @Test
    @DisplayName("GIVEN envelope sin userId THEN no llama al servicio")
    void whenNoUserId_thenDoesNotCallService() throws Exception {
        String json = objectMapper.writeValueAsString(PlatformEventEnvelope.builder()
                .eventType("conversation.created")
                .userId(null)
                .payload(Map.of(EventPayloadKeys.BOT_ID, "b", EventPayloadKeys.CONVERSATION_CONTEXT_ID, "c",
                        EventPayloadKeys.CHANNEL, "api", EventPayloadKeys.EXTERNAL_CONTACT_ID, "ext"))
                .build());

        consumer.handleConversationCreated(json);

        verify(contactApplicationService, never()).getOrCreateContact(any());
    }
}
