package com.tomirapaccioni.botplatform.crm.application.service;

import com.tomirapaccioni.botplatform.crm.application.dto.ContactResponse;
import com.tomirapaccioni.botplatform.crm.application.dto.LinkConversationRequest;
import com.tomirapaccioni.botplatform.crm.application.dto.ResolveContactRequest;
import com.tomirapaccioni.botplatform.crm.application.port.ContactLinkedEventPublisher;
import com.tomirapaccioni.botplatform.crm.domain.Contact;
import com.tomirapaccioni.botplatform.crm.domain.ContactConversation;
import com.tomirapaccioni.botplatform.crm.domain.ContactIdentifier;
import com.tomirapaccioni.botplatform.crm.infrastructure.persistence.ContactConversationRepository;
import com.tomirapaccioni.botplatform.crm.infrastructure.persistence.ContactIdentifierRepository;
import com.tomirapaccioni.botplatform.crm.infrastructure.persistence.ContactRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ContactApplicationServiceTest {

    @Mock
    private ContactRepository contactRepository;
    @Mock
    private ContactIdentifierRepository contactIdentifierRepository;
    @Mock
    private ContactConversationRepository contactConversationRepository;
    @Mock
    private ContactLinkedEventPublisher contactLinkedEventPublisher;

    private ContactApplicationService service;

    @BeforeEach
    void setUp() {
        service = new ContactApplicationService(contactRepository, contactIdentifierRepository, contactConversationRepository, contactLinkedEventPublisher);
    }

    @Nested
    @DisplayName("getOrCreateContact")
    class GetOrCreateContact {

        @Test
        @DisplayName("GIVEN no existe identificador THEN crea Contact y ContactIdentifier y devuelve respuesta")
        void createsContactAndIdentifierWhenNotFound() {
            ResolveContactRequest request = ResolveContactRequest.builder()
                    .userId(100L)
                    .botId("bot-1")
                    .channel("api")
                    .externalId("session-123")
                    .displayName("Test User")
                    .email("test@example.com")
                    .build();
            when(contactIdentifierRepository.findByContactUserIdAndContactBotIdAndChannelAndExternalId(100L, "bot-1", "api", "session-123"))
                    .thenReturn(Optional.empty());
            Contact savedContact = Contact.builder()
                    .id(1L)
                    .userId(100L)
                    .botId("bot-1")
                    .displayName("Test User")
                    .email("test@example.com")
                    .createdAt(LocalDateTime.now())
                    .updatedAt(LocalDateTime.now())
                    .build();
            when(contactRepository.save(any(Contact.class))).thenReturn(savedContact);

            ContactResponse result = service.getOrCreateContact(request);

            assertThat(result).isNotNull();
            assertThat(result.getId()).isEqualTo(1L);
            assertThat(result.getUserId()).isEqualTo(100L);
            assertThat(result.getDisplayName()).isEqualTo("Test User");
            assertThat(result.getEmail()).isEqualTo("test@example.com");
            ArgumentCaptor<Contact> contactCaptor = ArgumentCaptor.forClass(Contact.class);
            verify(contactRepository).save(contactCaptor.capture());
            assertThat(contactCaptor.getValue().getUserId()).isEqualTo(100L);
            assertThat(contactCaptor.getValue().getBotId()).isEqualTo("bot-1");
            verify(contactIdentifierRepository).save(any(ContactIdentifier.class));
        }

        @Test
        @DisplayName("GIVEN existe identificador THEN devuelve contacto existente sin crear nuevo")
        void returnsExistingContactWhenIdentifierExists() {
            ResolveContactRequest request = ResolveContactRequest.builder()
                    .userId(100L)
                    .channel("whatsapp")
                    .externalId("wa-456")
                    .build();
            Contact existing = Contact.builder()
                    .id(2L)
                    .userId(100L)
                    .displayName("Existing")
                    .createdAt(LocalDateTime.now())
                    .updatedAt(LocalDateTime.now())
                    .build();
            ContactIdentifier existingId = ContactIdentifier.builder()
                    .id(10L)
                    .contact(existing)
                    .channel("whatsapp")
                    .externalId("wa-456")
                    .build();
            when(contactIdentifierRepository.findByContactUserIdAndContactBotIdAndChannelAndExternalId(100L, null, "whatsapp", "wa-456"))
                    .thenReturn(Optional.of(existingId));

            ContactResponse result = service.getOrCreateContact(request);

            assertThat(result.getId()).isEqualTo(2L);
            assertThat(result.getDisplayName()).isEqualTo("Existing");
            verify(contactRepository, never()).save(any(Contact.class));
        }

        @Test
        @DisplayName("GIVEN request sin userId THEN lanza IllegalArgumentException")
        void throwsWhenUserIdMissing() {
            ResolveContactRequest request = ResolveContactRequest.builder()
                    .channel("api")
                    .externalId("x")
                    .build();
            assertThatThrownBy(() -> service.getOrCreateContact(request))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("userId");
        }

        @Test
        @DisplayName("GIVEN request sin channel THEN lanza IllegalArgumentException")
        void throwsWhenChannelBlank() {
            ResolveContactRequest request = ResolveContactRequest.builder()
                    .userId(1L)
                    .channel("")
                    .externalId("x")
                    .build();
            assertThatThrownBy(() -> service.getOrCreateContact(request))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("obligatorios");
        }
    }

    @Nested
    @DisplayName("linkConversation")
    class LinkConversation {

        @Test
        @DisplayName("GIVEN contacto existe y no hay enlace THEN crea ContactConversation")
        void createsLinkWhenContactExistsAndNoPreviousLink() {
            LinkConversationRequest request = LinkConversationRequest.builder()
                    .contactId(1L)
                    .conversationId("conv-789")
                    .botId("bot-1")
                    .channel("api")
                    .build();
            Contact contact = Contact.builder().id(1L).userId(10L).build();
            when(contactRepository.findById(1L)).thenReturn(Optional.of(contact));
            when(contactConversationRepository.findByContactIdAndConversationId(1L, "conv-789")).thenReturn(Optional.empty());

            service.linkConversation(request);

            ArgumentCaptor<ContactConversation> captor = ArgumentCaptor.forClass(ContactConversation.class);
            verify(contactConversationRepository).save(captor.capture());
            assertThat(captor.getValue().getConversationId()).isEqualTo("conv-789");
            assertThat(captor.getValue().getBotId()).isEqualTo("bot-1");
            assertThat(captor.getValue().getChannel()).isEqualTo("api");
            verify(contactLinkedEventPublisher).publishContactLinked(10L, 1L, "conv-789");
        }

        @Test
        @DisplayName("GIVEN ya existe enlace THEN no guarda de nuevo")
        void doesNotDuplicateWhenLinkAlreadyExists() {
            LinkConversationRequest request = LinkConversationRequest.builder()
                    .contactId(1L)
                    .conversationId("conv-789")
                    .botId("bot-1")
                    .channel("api")
                    .build();
            Contact contact = Contact.builder().id(1L).build();
            ContactConversation existing = ContactConversation.builder().id(5L).contact(contact).conversationId("conv-789").build();
            when(contactRepository.findById(1L)).thenReturn(Optional.of(contact));
            when(contactConversationRepository.findByContactIdAndConversationId(1L, "conv-789")).thenReturn(Optional.of(existing));

            service.linkConversation(request);

            verify(contactConversationRepository, never()).save(any(ContactConversation.class));
            verify(contactLinkedEventPublisher, never()).publishContactLinked(any(), any(), any());
        }

        @Test
        @DisplayName("GIVEN contacto no existe THEN lanza IllegalArgumentException")
        void throwsWhenContactNotFound() {
            LinkConversationRequest request = LinkConversationRequest.builder()
                    .contactId(999L)
                    .conversationId("c1")
                    .botId("b1")
                    .channel("api")
                    .build();
            when(contactRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.linkConversation(request))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Contacto no encontrado");
        }
    }
}
