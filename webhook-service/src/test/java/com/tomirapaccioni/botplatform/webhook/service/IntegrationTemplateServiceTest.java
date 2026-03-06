package com.tomirapaccioni.botplatform.webhook.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tomirapaccioni.botplatform.webhook.domain.IntegrationConfig;
import com.tomirapaccioni.botplatform.webhook.domain.IntegrationTemplate;
import com.tomirapaccioni.botplatform.webhook.dto.ActivateTemplateRequestDTO;
import com.tomirapaccioni.botplatform.webhook.repository.IntegrationTemplateRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("IntegrationTemplateService")
class IntegrationTemplateServiceTest {

    @Mock
    private IntegrationTemplateRepository templateRepository;
    @Mock
    private IntegrationConfigService integrationConfigService;

    private IntegrationTemplateService service;
    private IntegrationTemplate zapierTemplate;

    @BeforeEach
    void setUp() {
        service = new IntegrationTemplateService(templateRepository, integrationConfigService, new ObjectMapper());
        zapierTemplate = IntegrationTemplate.builder()
                .id(1L)
                .type("ZAPIER")
                .name("Zapier")
                .description("Conecta con Zapier")
                .defaultEvents("[\"message_processed\",\"limit_reached\"]")
                .active(true)
                .build();
    }

    @Test
    @DisplayName("listTemplates - retorna plantillas activas")
    void listTemplates_returnsActiveTemplates() {
        when(templateRepository.findByActiveTrueOrderByTypeAsc()).thenReturn(List.of(zapierTemplate));

        var result = service.listTemplates();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getType()).isEqualTo("ZAPIER");
        assertThat(result.get(0).getDefaultEvents()).containsExactly("message_processed", "limit_reached");
    }

    @Test
    @DisplayName("createFromTemplate - Given template Zapier When activate Then IntegrationConfig creada con url y secret")
    void createFromTemplate_zapier_createsIntegrationConfig() {
        when(templateRepository.findByIdAndActiveTrue(1L)).thenReturn(Optional.of(zapierTemplate));
        ActivateTemplateRequestDTO request = new ActivateTemplateRequestDTO();
        request.setUrl("https://hooks.zapier.com/hooks/catch/123/abc/");
        request.setName("Mi Zap");

        IntegrationConfig saved = IntegrationConfig.builder()
                .id(1L).userId(10L).type("ZAPIER").name("Mi Zap")
                .config("{}").active(true).createdAt(LocalDateTime.now()).updatedAt(LocalDateTime.now())
                .build();
        when(integrationConfigService.create(eq(10L), eq("ZAPIER"), eq("Mi Zap"), anyString()))
                .thenReturn(saved);

        var result = service.createFromTemplate(1L, 10L, request);

        assertThat(result).isPresent();
        ArgumentCaptor<String> configCaptor = ArgumentCaptor.forClass(String.class);
        verify(integrationConfigService).create(eq(10L), eq("ZAPIER"), eq("Mi Zap"), configCaptor.capture());
        String config = configCaptor.getValue();
        assertThat(config).contains("https://hooks.zapier.com/hooks/catch/123/abc/");
        assertThat(config).contains("message_processed");
        assertThat(config).contains("secret");
    }

    @Test
    @DisplayName("createFromTemplate - template no existe retorna empty")
    void createFromTemplate_templateNotFound_returnsEmpty() {
        when(templateRepository.findByIdAndActiveTrue(999L)).thenReturn(Optional.empty());

        var result = service.createFromTemplate(999L, 10L, new ActivateTemplateRequestDTO());

        assertThat(result).isEmpty();
        verify(integrationConfigService, org.mockito.Mockito.never()).create(anyLong(), anyString(), any(), anyString());
    }

    @Test
    @DisplayName("createFromTemplate - request null retorna empty")
    void createFromTemplate_nullRequest_returnsEmpty() {
        when(templateRepository.findByIdAndActiveTrue(1L)).thenReturn(Optional.of(zapierTemplate));

        var result = service.createFromTemplate(1L, 10L, null);

        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("createFromTemplate - usa events del request si se proporcionan")
    void createFromTemplate_withCustomEvents_usesRequestEvents() {
        when(templateRepository.findByIdAndActiveTrue(1L)).thenReturn(Optional.of(zapierTemplate));
        ActivateTemplateRequestDTO request = new ActivateTemplateRequestDTO();
        request.setUrl("https://hooks.zapier.com/1");
        request.setEvents(List.of("bot_published"));

        when(integrationConfigService.create(anyLong(), anyString(), any(), anyString()))
                .thenReturn(IntegrationConfig.builder().id(1L).build());

        service.createFromTemplate(1L, 10L, request);

        ArgumentCaptor<String> configCaptor = ArgumentCaptor.forClass(String.class);
        verify(integrationConfigService).create(anyLong(), anyString(), any(), configCaptor.capture());
        assertThat(configCaptor.getValue()).contains("bot_published");
    }
}
