package com.tomirapaccioni.botplatform.webhook.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tomirapaccioni.botplatform.webhook.client.CrmClient;
import com.tomirapaccioni.botplatform.webhook.client.WebhookHttpClient;
import com.tomirapaccioni.botplatform.webhook.config.WebhookRetryProperties;
import com.tomirapaccioni.botplatform.webhook.domain.DeliveryStatus;
import com.tomirapaccioni.botplatform.webhook.domain.WebhookDelivery;
import com.tomirapaccioni.botplatform.webhook.domain.WebhookEndpoint;
import com.tomirapaccioni.botplatform.webhook.domain.WebhookEventType;
import com.tomirapaccioni.botplatform.webhook.repository.WebhookDeliveryRepository;
import com.tomirapaccioni.botplatform.webhook.repository.WebhookEndpointRepository;
import com.tomirapaccioni.botplatform.webhook.service.signature.SignatureService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.*;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
@DisplayName("WebhookDeliveryService")
class WebhookDeliveryServiceTest {

    @Mock
    private WebhookEndpointService endpointService;
    @Mock
    private WebhookEndpointRepository endpointRepository;
    @Mock
    private WebhookDeliveryRepository deliveryRepository;
    @Mock
    private WebhookHttpClient webhookHttpClient;
    @Mock
    private SignatureService signatureService;
    @Mock
    private CrmClient crmClient;
    @Mock
    private IntegrationConfigService integrationConfigService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Captor
    private ArgumentCaptor<WebhookDelivery> deliveryCaptor;

    @BeforeEach
    void setUp() {
        lenient().when(integrationConfigService.findActiveByUserIdAndEvent(anyLong(), eq("ZAPIER"), any(WebhookEventType.class)))
                .thenReturn(List.of());
    }

    @Test
    @DisplayName("dispatchEvent - userId null no guarda")
    void dispatchEvent_userIdNull_doesNotSave() {
        Clock clock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
        WebhookRetryProperties props = new WebhookRetryProperties();
        WebhookDeliveryService service = new WebhookDeliveryService(
                endpointService, endpointRepository, deliveryRepository, webhookHttpClient,
                signatureService, objectMapper, clock, props, crmClient, integrationConfigService
        );
        service.dispatchEvent(null, WebhookEventType.bot_published, Map.of("k", "v"));
        verify(deliveryRepository, never()).save(any());
    }

    @Test
    @DisplayName("dispatchEvent - eventType null no guarda")
    void dispatchEvent_eventTypeNull_doesNotSave() {
        Clock clock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
        WebhookRetryProperties props = new WebhookRetryProperties();
        WebhookDeliveryService service = new WebhookDeliveryService(
                endpointService, endpointRepository, deliveryRepository, webhookHttpClient,
                signatureService, objectMapper, clock, props, crmClient, integrationConfigService
        );
        service.dispatchEvent(10L, null, Map.of("k", "v"));
        verify(deliveryRepository, never()).save(any());
    }

    @Test
    @DisplayName("dispatchEvent - payload null no guarda")
    void dispatchEvent_payloadNull_doesNotSave() {
        Clock clock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
        WebhookRetryProperties props = new WebhookRetryProperties();
        WebhookDeliveryService service = new WebhookDeliveryService(
                endpointService, endpointRepository, deliveryRepository, webhookHttpClient,
                signatureService, objectMapper, clock, props, crmClient, integrationConfigService
        );
        service.dispatchEvent(10L, WebhookEventType.bot_published, null);
        verify(deliveryRepository, never()).save(any());
    }

    @Test
    @DisplayName("retryDelivery - deliveryId null returns false")
    void retryDelivery_deliveryIdNull_returnsFalse() {
        Clock clock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
        WebhookRetryProperties props = new WebhookRetryProperties();
        WebhookDeliveryService service = new WebhookDeliveryService(
                endpointService, endpointRepository, deliveryRepository, webhookHttpClient,
                signatureService, objectMapper, clock, props, crmClient, integrationConfigService
        );
        assertThat(service.retryDelivery(null, 1L)).isFalse();
        verify(deliveryRepository, never()).save(any());
    }

    @Test
    @DisplayName("retryDelivery - delivery not found returns false")
    void retryDelivery_notFound_returnsFalse() {
        Clock clock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
        WebhookRetryProperties props = new WebhookRetryProperties();
        when(deliveryRepository.findById(999L)).thenReturn(Optional.empty());
        WebhookDeliveryService service = new WebhookDeliveryService(
                endpointService, endpointRepository, deliveryRepository, webhookHttpClient,
                signatureService, objectMapper, clock, props, crmClient, integrationConfigService
        );
        assertThat(service.retryDelivery(999L, 1L)).isFalse();
    }

    @Test
    @DisplayName("retryDelivery - delivery not FAILED returns false")
    void retryDelivery_notFailed_returnsFalse() {
        Clock clock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
        WebhookRetryProperties props = new WebhookRetryProperties();
        WebhookDelivery delivery = WebhookDelivery.builder().id(1L).endpointId(1L).status(DeliveryStatus.PENDING).build();
        when(deliveryRepository.findById(1L)).thenReturn(Optional.of(delivery));
        WebhookDeliveryService service = new WebhookDeliveryService(
                endpointService, endpointRepository, deliveryRepository, webhookHttpClient,
                signatureService, objectMapper, clock, props, crmClient, integrationConfigService
        );
        assertThat(service.retryDelivery(1L, 1L)).isFalse();
    }

    @Test
    @DisplayName("retryDelivery - success resets to PENDING")
    void retryDelivery_success_resetsToPending() {
        Clock clock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
        WebhookRetryProperties props = new WebhookRetryProperties();
        WebhookDelivery delivery = WebhookDelivery.builder().id(1L).endpointId(1L).status(DeliveryStatus.FAILED).build();
        when(deliveryRepository.findById(1L)).thenReturn(Optional.of(delivery));
        when(endpointService.findByIdAndUserId(1L, 10L)).thenReturn(Optional.of(WebhookEndpoint.builder().id(1L).build()));
        WebhookDeliveryService service = new WebhookDeliveryService(
                endpointService, endpointRepository, deliveryRepository, webhookHttpClient,
                signatureService, objectMapper, clock, props, crmClient, integrationConfigService
        );
        assertThat(service.retryDelivery(1L, 10L)).isTrue();
        verify(deliveryRepository).save(deliveryCaptor.capture());
        assertThat(deliveryCaptor.getValue().getStatus()).isEqualTo(DeliveryStatus.PENDING);
    }

    @Test
    @DisplayName("getDeliveriesByEndpointId - limita a 100")
    void getDeliveriesByEndpointId_limitsTo100() {
        Clock clock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
        WebhookRetryProperties props = new WebhookRetryProperties();
        WebhookDeliveryService service = new WebhookDeliveryService(
                endpointService, endpointRepository, deliveryRepository, webhookHttpClient,
                signatureService, objectMapper, clock, props, crmClient, integrationConfigService
        );
        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        when(deliveryRepository.findByEndpointIdOrderByCreatedAtDesc(eq(1L), pageableCaptor.capture())).thenReturn(List.of());
        service.getDeliveriesByEndpointId(1L, 500);
        assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(100);
    }

    @Test
    @DisplayName("dispatchEvent - endpoints vacío -> no guarda deliveries")
    void dispatchEvent_noEndpoints_doesNotSave() {
        // Given
        Clock clock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
        WebhookRetryProperties props = new WebhookRetryProperties();
        WebhookDeliveryService service = new WebhookDeliveryService(
                endpointService, endpointRepository, deliveryRepository, webhookHttpClient,
                signatureService, objectMapper, clock, props, crmClient, integrationConfigService
        );
        when(endpointService.findActiveByUserIdAndEvent(10L, WebhookEventType.bot_published)).thenReturn(List.of());

        // When
        service.dispatchEvent(10L, WebhookEventType.bot_published, Map.of("k", "v"));

        // Then
        verify(deliveryRepository, never()).save(any());
    }

    @Test
    @DisplayName("dispatchEvent - endpoints con 2 registros -> crea 2 deliveries PENDING")
    void dispatchEvent_twoEndpoints_createsTwoDeliveries() {
        // Given
        Clock clock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
        WebhookRetryProperties props = new WebhookRetryProperties();
        WebhookDeliveryService service = new WebhookDeliveryService(
                endpointService, endpointRepository, deliveryRepository, webhookHttpClient,
                signatureService, objectMapper, clock, props, crmClient, integrationConfigService
        );
        WebhookEndpoint ep1 = WebhookEndpoint.builder().id(1L).secret("s1").url("u1").build();
        WebhookEndpoint ep2 = WebhookEndpoint.builder().id(2L).secret("s2").url("u2").build();
        when(endpointService.findActiveByUserIdAndEvent(10L, WebhookEventType.bot_published)).thenReturn(List.of(ep1, ep2));

        // When
        service.dispatchEvent(10L, WebhookEventType.bot_published, Map.of("k", "v"));

        // Then
        verify(deliveryRepository, times(2)).save(deliveryCaptor.capture());
        assertThat(deliveryCaptor.getAllValues())
                .allSatisfy(d -> {
                    assertThat(d.getStatus()).isEqualTo(DeliveryStatus.PENDING);
                    assertThat(d.getRetryCount()).isEqualTo(0);
                    assertThat(d.getEventType()).isEqualTo(WebhookEventType.bot_published);
                    assertThat(d.getPayload()).contains("\"event\":\"bot_published\"");
                });
    }

    @Test
    @DisplayName("dispatchEvent message_processed con conversationId enriquece payload")
    void dispatchEvent_messageProcessed_conversationId_enrichesPayload() {
        Clock clock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
        WebhookRetryProperties props = new WebhookRetryProperties();
        when(crmClient.getContactIdByConversation(10L, "conv-88")).thenReturn(Optional.empty());
        WebhookEndpoint ep = WebhookEndpoint.builder().id(1L).secret("s").url("https://u").build();
        when(endpointService.findActiveByUserIdAndEvent(10L, WebhookEventType.message_processed)).thenReturn(List.of(ep));
        WebhookDeliveryService service = new WebhookDeliveryService(
                endpointService, endpointRepository, deliveryRepository, webhookHttpClient,
                signatureService, objectMapper, clock, props, crmClient, integrationConfigService
        );
        Map<String, Object> payload = Map.of("botId", "b1", "conversationId", "conv-88");
        service.dispatchEvent(10L, WebhookEventType.message_processed, payload);
        verify(deliveryRepository).save(deliveryCaptor.capture());
        assertThat(deliveryCaptor.getValue().getPayload()).contains("conversation_id").contains("conv-88");
    }

    @Test
    @DisplayName("dispatchEvent message_processed con conversationContextId enriquece payload con conversation_id y contact_id si CRM responde")
    void dispatchEvent_messageProcessed_enrichesPayloadWithCrm() {
        Clock clock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
        WebhookRetryProperties props = new WebhookRetryProperties();
        when(crmClient.getContactIdByConversation(10L, "conv-99")).thenReturn(Optional.of(50L));
        WebhookEndpoint ep = WebhookEndpoint.builder().id(1L).secret("s").url("https://u").build();
        when(endpointService.findActiveByUserIdAndEvent(10L, WebhookEventType.message_processed)).thenReturn(List.of(ep));
        WebhookDeliveryService service = new WebhookDeliveryService(
                endpointService, endpointRepository, deliveryRepository, webhookHttpClient,
                signatureService, objectMapper, clock, props, crmClient, integrationConfigService
        );
        Map<String, Object> payload = Map.of("botId", "b1", "conversationContextId", "conv-99");

        service.dispatchEvent(10L, WebhookEventType.message_processed, payload);

        verify(deliveryRepository).save(deliveryCaptor.capture());
        String savedPayload = deliveryCaptor.getValue().getPayload();
        assertThat(savedPayload).contains("conversation_id").contains("conv-99").contains("contact_id").contains("50");
    }

    @Test
    @DisplayName("attemptDelivery - endpoint inexistente -> marca FAILED y guarda")
    void attemptDelivery_endpointNotFound_marksFailed() {
        // Given
        Clock clock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
        WebhookRetryProperties props = new WebhookRetryProperties();
        WebhookDeliveryService service = new WebhookDeliveryService(
                endpointService, endpointRepository, deliveryRepository, webhookHttpClient,
                signatureService, objectMapper, clock, props, crmClient, integrationConfigService
        );
        WebhookDelivery delivery = WebhookDelivery.builder()
                .id(5L)
                .endpointId(999L)
                .eventType(WebhookEventType.bot_published)
                .payload("{\"x\":1}")
                .status(DeliveryStatus.PENDING)
                .retryCount(0)
                .build();
        when(endpointRepository.findById(999L)).thenReturn(Optional.empty());

        // When
        service.attemptDelivery(delivery, LocalDateTime.now(clock));

        // Then
        verify(deliveryRepository).save(deliveryCaptor.capture());
        assertThat(deliveryCaptor.getValue().getStatus()).isEqualTo(DeliveryStatus.FAILED);
        assertThat(deliveryCaptor.getValue().getErrorMessage()).isEqualTo("Endpoint not found");
    }

    @Test
    @DisplayName("attemptDelivery - HTTP OK -> marca SENT con responseCode y sentAt")
    void attemptDelivery_success_marksSent() {
        // Given
        Clock clock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
        WebhookRetryProperties props = new WebhookRetryProperties();
        WebhookDeliveryService service = new WebhookDeliveryService(
                endpointService, endpointRepository, deliveryRepository, webhookHttpClient,
                signatureService, objectMapper, clock, props, crmClient, integrationConfigService
        );
        WebhookEndpoint endpoint = WebhookEndpoint.builder().id(1L).url("https://example.com").secret("secret").build();
        WebhookDelivery delivery = WebhookDelivery.builder()
                .id(5L)
                .endpointId(1L)
                .eventType(WebhookEventType.bot_published)
                .payload("{\"x\":1}")
                .status(DeliveryStatus.PENDING)
                .retryCount(0)
                .build();
        when(endpointRepository.findById(1L)).thenReturn(Optional.of(endpoint));
        when(signatureService.sign(anyString(), anyString())).thenReturn("sha256=abc");
        when(webhookHttpClient.postJson(eq("https://example.com"), eq("{\"x\":1}"), any(HttpHeaders.class)))
                .thenReturn(new ResponseEntity<>("ok", HttpStatus.OK));

        LocalDateTime now = LocalDateTime.now(clock);

        // When
        service.attemptDelivery(delivery, now);

        // Then
        verify(deliveryRepository).save(deliveryCaptor.capture());
        WebhookDelivery saved = deliveryCaptor.getValue();
        assertThat(saved.getStatus()).isEqualTo(DeliveryStatus.SENT);
        assertThat(saved.getResponseCode()).isEqualTo(200);
        assertThat(saved.getSentAt()).isEqualTo(now);
    }

    @Test
    @DisplayName("attemptDelivery - excepción HTTP -> reintenta con backoff exponencial")
    void attemptDelivery_failure_setsNextRetry() {
        // Given
        Clock clock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
        WebhookRetryProperties props = new WebhookRetryProperties();
        props.setMaxRetries(5);
        props.setInitialRetrySeconds(30);
        WebhookDeliveryService service = new WebhookDeliveryService(
                endpointService, endpointRepository, deliveryRepository, webhookHttpClient,
                signatureService, objectMapper, clock, props, crmClient, integrationConfigService
        );
        WebhookEndpoint endpoint = WebhookEndpoint.builder().id(1L).url("https://example.com").secret("secret").build();
        WebhookDelivery delivery = WebhookDelivery.builder()
                .id(5L)
                .endpointId(1L)
                .eventType(WebhookEventType.bot_published)
                .payload("{\"x\":1}")
                .status(DeliveryStatus.PENDING)
                .retryCount(0)
                .build();
        when(endpointRepository.findById(1L)).thenReturn(Optional.of(endpoint));
        when(signatureService.sign(anyString(), anyString())).thenReturn("sha256=abc");
        when(webhookHttpClient.postJson(anyString(), anyString(), any(HttpHeaders.class)))
                .thenThrow(new RuntimeException("boom"));

        LocalDateTime now = LocalDateTime.now(clock);

        // When
        service.attemptDelivery(delivery, now);

        // Then
        verify(deliveryRepository).save(deliveryCaptor.capture());
        WebhookDelivery saved = deliveryCaptor.getValue();
        assertThat(saved.getStatus()).isEqualTo(DeliveryStatus.PENDING);
        assertThat(saved.getRetryCount()).isEqualTo(1);
        assertThat(saved.getNextRetryAt()).isEqualTo(now.plusSeconds(30));
        assertThat(saved.getErrorMessage()).isEqualTo("boom");
    }

    @Test
    @DisplayName("attemptDelivery - alcanza maxRetries -> marca FAILED")
    void attemptDelivery_failure_reachesMax_marksFailed() {
        // Given
        Clock clock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
        WebhookRetryProperties props = new WebhookRetryProperties();
        props.setMaxRetries(1);
        props.setInitialRetrySeconds(30);
        WebhookDeliveryService service = new WebhookDeliveryService(
                endpointService, endpointRepository, deliveryRepository, webhookHttpClient,
                signatureService, objectMapper, clock, props, crmClient, integrationConfigService
        );
        WebhookEndpoint endpoint = WebhookEndpoint.builder().id(1L).url("https://example.com").secret("secret").build();
        WebhookDelivery delivery = WebhookDelivery.builder()
                .id(5L)
                .endpointId(1L)
                .eventType(WebhookEventType.bot_published)
                .payload("{\"x\":1}")
                .status(DeliveryStatus.PENDING)
                .retryCount(0)
                .build();
        when(endpointRepository.findById(1L)).thenReturn(Optional.of(endpoint));
        when(signatureService.sign(anyString(), anyString())).thenReturn("sha256=abc");
        when(webhookHttpClient.postJson(anyString(), anyString(), any(HttpHeaders.class)))
                .thenThrow(new RuntimeException("boom"));

        // When
        service.attemptDelivery(delivery, LocalDateTime.now(clock));

        // Then
        verify(deliveryRepository).save(deliveryCaptor.capture());
        WebhookDelivery saved = deliveryCaptor.getValue();
        assertThat(saved.getStatus()).isEqualTo(DeliveryStatus.FAILED);
        assertThat(saved.getRetryCount()).isEqualTo(1);
        assertThat(saved.getNextRetryAt()).isNull();
    }

    @Test
    @DisplayName("retryDelaySeconds (privado) - calcula backoff exponencial")
    void retryDelaySeconds_privateMethod_exponentialBackoff() {
        // Given
        Clock clock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
        WebhookRetryProperties props = new WebhookRetryProperties();
        props.setInitialRetrySeconds(30);
        WebhookDeliveryService service = new WebhookDeliveryService(
                endpointService, endpointRepository, deliveryRepository, webhookHttpClient,
                signatureService, objectMapper, clock, props, crmClient, integrationConfigService
        );

        // When
        int seconds = ReflectionTestUtils.invokeMethod(service, "retryDelaySeconds", 3);

        // Then
        assertThat(seconds).isEqualTo(120);
    }
}

