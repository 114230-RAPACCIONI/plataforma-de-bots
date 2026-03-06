package com.tomirapaccioni.botplatform.webhook.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tomirapaccioni.botplatform.webhook.domain.IntegrationConfig;
import com.tomirapaccioni.botplatform.webhook.domain.IntegrationTemplate;
import com.tomirapaccioni.botplatform.webhook.domain.WebhookEventType;
import com.tomirapaccioni.botplatform.webhook.dto.ActivateTemplateRequestDTO;
import com.tomirapaccioni.botplatform.webhook.dto.IntegrationTemplateResponseDTO;
import com.tomirapaccioni.botplatform.webhook.repository.IntegrationTemplateRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Servicio del marketplace: listar plantillas y crear integraciones desde plantillas.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class IntegrationTemplateService {

    private static final TypeReference<List<String>> LIST_STRING = new TypeReference<>() {};

    private final IntegrationTemplateRepository templateRepository;
    private final IntegrationConfigService integrationConfigService;
    private final ObjectMapper objectMapper;

    public List<IntegrationTemplateResponseDTO> listTemplates() {
        return templateRepository.findByActiveTrueOrderByTypeAsc().stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    public Optional<IntegrationTemplateResponseDTO> getTemplateById(Long id) {
        return templateRepository.findByIdAndActiveTrue(id)
                .map(this::toResponse);
    }

    /**
     * Crea una IntegrationConfig a partir de una plantilla.
     * El usuario proporciona url (y opcionalmente name, events).
     */
    @Transactional
    public Optional<IntegrationConfig> createFromTemplate(Long templateId, Long userId, ActivateTemplateRequestDTO request) {
        if (userId == null || request == null) return Optional.empty();
        Optional<IntegrationTemplate> templateOpt = templateRepository.findByIdAndActiveTrue(templateId);
        if (templateOpt.isEmpty()) return Optional.empty();

        IntegrationTemplate template = templateOpt.get();
        List<String> events = resolveEvents(request.getEvents(), template.getDefaultEvents());
        if (events.isEmpty()) {
            throw new IllegalArgumentException("Al menos un evento es requerido");
        }

        String secret = UUID.randomUUID().toString();
        Map<String, Object> configMap = Map.of(
                "url", request.getUrl().trim(),
                "events", events,
                "secret", secret
        );
        String configJson;
        try {
            configJson = objectMapper.writeValueAsString(configMap);
        } catch (Exception e) {
            throw new IllegalArgumentException("Error al construir config: " + e.getMessage());
        }

        String name = (request.getName() != null && !request.getName().isBlank())
                ? request.getName()
                : template.getName() + " (" + template.getType() + ")";

        IntegrationConfig created = integrationConfigService.create(
                userId, template.getType(), name, configJson);
        log.info("Integración creada desde plantilla: templateId={}, type={}, userId={}", templateId, template.getType(), userId);
        return Optional.of(created);
    }

    private List<String> resolveEvents(List<String> requestEvents, String defaultEventsJson) {
        if (requestEvents != null && !requestEvents.isEmpty()) {
            return requestEvents.stream()
                    .filter(e -> e != null && !e.isBlank())
                    .collect(Collectors.toList());
        }
        if (defaultEventsJson != null && !defaultEventsJson.isBlank()) {
            try {
                return objectMapper.readValue(defaultEventsJson, LIST_STRING);
            } catch (Exception e) {
                log.warn("Error parseando defaultEvents: {}", e.getMessage());
            }
        }
        return List.of(WebhookEventType.message_processed.name());
    }

    private IntegrationTemplateResponseDTO toResponse(IntegrationTemplate t) {
        List<String> events = new ArrayList<>();
        if (t.getDefaultEvents() != null && !t.getDefaultEvents().isBlank()) {
            try {
                events = objectMapper.readValue(t.getDefaultEvents(), LIST_STRING);
            } catch (Exception ignored) {}
        }
        return IntegrationTemplateResponseDTO.builder()
                .id(t.getId())
                .type(t.getType())
                .name(t.getName())
                .description(t.getDescription())
                .documentationUrl(t.getDocumentationUrl())
                .defaultEvents(events)
                .build();
    }
}
