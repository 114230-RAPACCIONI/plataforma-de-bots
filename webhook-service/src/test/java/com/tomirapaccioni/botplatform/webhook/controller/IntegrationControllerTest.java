package com.tomirapaccioni.botplatform.webhook.controller;

import com.tomirapaccioni.botplatform.webhook.WebhookServiceApplication;
import com.tomirapaccioni.botplatform.webhook.config.security.CurrentUserProvider;
import com.tomirapaccioni.botplatform.webhook.domain.IntegrationConfig;
import com.tomirapaccioni.botplatform.webhook.dto.IntegrationTemplateResponseDTO;
import com.tomirapaccioni.botplatform.webhook.service.IntegrationConfigService;
import com.tomirapaccioni.botplatform.webhook.service.IntegrationTemplateService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = WebhookServiceApplication.class)
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
@DisplayName("IntegrationController")
class IntegrationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private IntegrationConfigService integrationConfigService;
    @MockitoBean
    private IntegrationTemplateService templateService;
    @MockitoBean
    private CurrentUserProvider currentUserProvider;

    @Test
    @DisplayName("GET /api/webhooks/integrations - sin usuario -> 401")
    void list_withoutUser_returns401() throws Exception {
        when(currentUserProvider.getCurrentUserId()).thenReturn(Optional.empty());
        mockMvc.perform(get("/api/webhooks/integrations"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("GET /api/webhooks/integrations - ok -> 200")
    void list_ok_returns200() throws Exception {
        when(currentUserProvider.getCurrentUserId()).thenReturn(Optional.of(10L));
        IntegrationConfig config = IntegrationConfig.builder()
                .id(1L).userId(10L).type("ZAPIER").name("My Zap")
                .config("{\"url\":\"https://zapier.com/hooks/1\",\"events\":[\"bot_published\"]}")
                .active(true).createdAt(LocalDateTime.now()).updatedAt(LocalDateTime.now())
                .build();
        when(integrationConfigService.findByUserId(10L)).thenReturn(List.of(config));
        mockMvc.perform(get("/api/webhooks/integrations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].type").value("ZAPIER"))
                .andExpect(jsonPath("$[0].name").value("My Zap"));
    }

    @Test
    @DisplayName("GET /api/webhooks/integrations/{id} - encontrado -> 200")
    void getById_found_returns200() throws Exception {
        when(currentUserProvider.getCurrentUserId()).thenReturn(Optional.of(10L));
        IntegrationConfig config = IntegrationConfig.builder()
                .id(1L).userId(10L).type("ZAPIER").name("My Zap")
                .config("{\"url\":\"https://zapier.com/hooks/1\",\"events\":[\"bot_published\"]}")
                .active(true).createdAt(LocalDateTime.now()).updatedAt(LocalDateTime.now())
                .build();
        when(integrationConfigService.findByIdAndUserId(1L, 10L)).thenReturn(Optional.of(config));
        mockMvc.perform(get("/api/webhooks/integrations/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.type").value("ZAPIER"));
    }

    @Test
    @DisplayName("GET /api/webhooks/integrations/{id} - no encontrado -> 404")
    void getById_notFound_returns404() throws Exception {
        when(currentUserProvider.getCurrentUserId()).thenReturn(Optional.of(10L));
        when(integrationConfigService.findByIdAndUserId(1L, 10L)).thenReturn(Optional.empty());
        mockMvc.perform(get("/api/webhooks/integrations/1"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("POST /api/webhooks/integrations - ok -> 201")
    void create_ok_returns201() throws Exception {
        when(currentUserProvider.getCurrentUserId()).thenReturn(Optional.of(10L));
        IntegrationConfig created = IntegrationConfig.builder()
                .id(1L).userId(10L).type("ZAPIER").name("Zapier 1")
                .config("{\"url\":\"https://hooks.zapier.com/1\",\"events\":[\"bot_published\"]}")
                .active(true).createdAt(LocalDateTime.now()).updatedAt(LocalDateTime.now())
                .build();
        when(integrationConfigService.create(eq(10L), eq("ZAPIER"), any(), anyString()))
                .thenReturn(created);
        mockMvc.perform(post("/api/webhooks/integrations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"ZAPIER\",\"name\":\"Zapier 1\",\"config\":\"{\\\"url\\\":\\\"https://hooks.zapier.com/1\\\",\\\"events\\\":[\\\"bot_published\\\"]}\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1));
    }

    @Test
    @DisplayName("POST /api/webhooks/integrations - service lanza IllegalArgumentException -> 400")
    void create_serviceThrows_returns400() throws Exception {
        when(currentUserProvider.getCurrentUserId()).thenReturn(Optional.of(10L));
        when(integrationConfigService.create(anyLong(), anyString(), any(), anyString()))
                .thenThrow(new IllegalArgumentException("Zapier config debe incluir 'url'"));
        mockMvc.perform(post("/api/webhooks/integrations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type":"ZAPIER","name":"Bad","config":"{}"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());
    }

    @Test
    @DisplayName("DELETE /api/webhooks/integrations/{id} - eliminado -> 204")
    void delete_found_returns204() throws Exception {
        when(currentUserProvider.getCurrentUserId()).thenReturn(Optional.of(10L));
        when(integrationConfigService.delete(1L, 10L)).thenReturn(true);
        mockMvc.perform(delete("/api/webhooks/integrations/1"))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("PATCH /api/webhooks/integrations/{id} - ok -> 200")
    void update_ok_returns200() throws Exception {
        when(currentUserProvider.getCurrentUserId()).thenReturn(Optional.of(10L));
        IntegrationConfig updated = IntegrationConfig.builder()
                .id(1L).userId(10L).type("ZAPIER").name("Updated Zap")
                .config("{\"url\":\"https://hooks.zapier.com/1\",\"events\":[\"bot_published\"]}")
                .active(true).createdAt(LocalDateTime.now()).updatedAt(LocalDateTime.now())
                .build();
        when(integrationConfigService.update(eq(1L), eq(10L), any(), any(), any()))
                .thenReturn(Optional.of(updated));
        mockMvc.perform(patch("/api/webhooks/integrations/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Updated Zap\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Updated Zap"));
    }

    @Test
    @DisplayName("PATCH /api/webhooks/integrations/{id} - no encontrado -> 404")
    void update_notFound_returns404() throws Exception {
        when(currentUserProvider.getCurrentUserId()).thenReturn(Optional.of(10L));
        when(integrationConfigService.update(eq(1L), eq(10L), any(), any(), any())).thenReturn(Optional.empty());
        mockMvc.perform(patch("/api/webhooks/integrations/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"New\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("DELETE /api/webhooks/integrations/{id} - no encontrado -> 404")
    void delete_notFound_returns404() throws Exception {
        when(currentUserProvider.getCurrentUserId()).thenReturn(Optional.of(10L));
        when(integrationConfigService.delete(1L, 10L)).thenReturn(false);
        mockMvc.perform(delete("/api/webhooks/integrations/1"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /api/webhooks/integrations/templates - retorna lista (marketplace)")
    void listTemplates_returns200() throws Exception {
        IntegrationTemplateResponseDTO t = IntegrationTemplateResponseDTO.builder()
                .id(1L).type("ZAPIER").name("Zapier").description("Conecta con Zapier")
                .defaultEvents(List.of("message_processed")).build();
        when(templateService.listTemplates()).thenReturn(List.of(t));
        mockMvc.perform(get("/api/webhooks/integrations/templates"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].type").value("ZAPIER"));
    }

    @Test
    @DisplayName("POST /api/webhooks/integrations/from-template/{id} - ok -> 201")
    void createFromTemplate_ok_returns201() throws Exception {
        when(currentUserProvider.getCurrentUserId()).thenReturn(Optional.of(10L));
        IntegrationConfig created = IntegrationConfig.builder()
                .id(1L).userId(10L).type("ZAPIER").name("Zapier (ZAPIER)")
                .config("{\"url\":\"https://hooks.zapier.com/1\",\"events\":[\"message_processed\"],\"secret\":\"***\"}")
                .active(true).createdAt(LocalDateTime.now()).updatedAt(LocalDateTime.now())
                .build();
        when(templateService.createFromTemplate(eq(1L), eq(10L), any())).thenReturn(Optional.of(created));
        mockMvc.perform(post("/api/webhooks/integrations/from-template/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"https://hooks.zapier.com/1\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.type").value("ZAPIER"));
    }
}
