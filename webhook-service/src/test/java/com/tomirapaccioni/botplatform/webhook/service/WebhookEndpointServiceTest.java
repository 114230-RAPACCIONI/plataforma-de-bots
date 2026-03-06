package com.tomirapaccioni.botplatform.webhook.service;

import com.tomirapaccioni.botplatform.webhook.domain.WebhookEndpoint;
import com.tomirapaccioni.botplatform.webhook.domain.WebhookEventType;
import com.tomirapaccioni.botplatform.webhook.repository.WebhookEndpointRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("WebhookEndpointService")
class WebhookEndpointServiceTest {

    @Mock
    private WebhookEndpointRepository repository;

    @InjectMocks
    private WebhookEndpointService service;

    @Test
    @DisplayName("create - events vacío -> IllegalArgumentException")
    void create_eventsEmpty_throws() {
        // Given
        Long userId = 10L;

        // When / Then
        assertThatThrownBy(() -> service.create(userId, "https://example.com", null, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(repository);
    }

    @Test
    @DisplayName("create - secret null -> genera secret y persiste")
    void create_secretNull_generatesSecretAndSaves() {
        // Given
        Long userId = 10L;
        when(repository.save(any(WebhookEndpoint.class))).thenAnswer(inv -> {
            WebhookEndpoint saved = inv.getArgument(0);
            saved.setId(99L);
            return saved;
        });

        // When
        WebhookEndpoint created = service.create(userId, "https://example.com", null, List.of(WebhookEventType.bot_published));

        // Then
        assertThat(created.getId()).isEqualTo(99L);
        assertThat(created.getUserId()).isEqualTo(userId);
        assertThat(created.getUrl()).isEqualTo("https://example.com");
        assertThat(created.getSecret()).isNotBlank();
        assertThat(created.getEvents()).containsExactly(WebhookEventType.bot_published);
        assertThat(created.getActive()).isTrue();
        verify(repository).save(any(WebhookEndpoint.class));
    }

    @Test
    @DisplayName("deleteByIdAndUserId - no existe -> false")
    void delete_notFound_returnsFalse() {
        // Given
        when(repository.findByIdAndUserId(1L, 10L)).thenReturn(Optional.empty());

        // When
        boolean deleted = service.deleteByIdAndUserId(1L, 10L);

        // Then
        assertThat(deleted).isFalse();
        verify(repository, never()).delete(any());
    }

    @Test
    @DisplayName("deleteByIdAndUserId - existe -> delete y true")
    void delete_found_deletesAndReturnsTrue() {
        // Given
        WebhookEndpoint endpoint = WebhookEndpoint.builder().id(1L).userId(10L).url("u").secret("s").active(true).build();
        when(repository.findByIdAndUserId(1L, 10L)).thenReturn(Optional.of(endpoint));

        // When
        boolean deleted = service.deleteByIdAndUserId(1L, 10L);

        // Then
        assertThat(deleted).isTrue();
        ArgumentCaptor<WebhookEndpoint> captor = ArgumentCaptor.forClass(WebhookEndpoint.class);
        verify(repository).delete(captor.capture());
        assertThat(captor.getValue().getId()).isEqualTo(1L);
    }
}

