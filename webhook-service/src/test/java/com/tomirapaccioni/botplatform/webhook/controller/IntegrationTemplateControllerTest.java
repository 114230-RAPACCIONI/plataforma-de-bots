package com.tomirapaccioni.botplatform.webhook.controller;

import com.tomirapaccioni.botplatform.webhook.WebhookServiceApplication;
import com.tomirapaccioni.botplatform.webhook.config.security.CurrentUserProvider;
import com.tomirapaccioni.botplatform.webhook.domain.IntegrationConfig;
import com.tomirapaccioni.botplatform.webhook.domain.IntegrationTemplate;
import com.tomirapaccioni.botplatform.webhook.dto.IntegrationTemplateResponseDTO;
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
@DisplayName("IntegrationTemplateController")
class IntegrationTemplateControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private IntegrationTemplateService templateService;
    @MockitoBean
    private CurrentUserProvider currentUserProvider;

    @Test
    @DisplayName("GET /integration-templates - retorna lista")
    void listTemplates_returnsList() throws Exception {
        IntegrationTemplateResponseDTO t = IntegrationTemplateResponseDTO.builder()
                .id(1L).type("ZAPIER").name("Zapier")
                .description("Conecta con Zapier")
                .defaultEvents(List.of("message_processed"))
                .build();
        when(templateService.listTemplates()).thenReturn(List.of(t));

        mockMvc.perform(get("/api/webhooks/integration-templates"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].type").value("ZAPIER"))
                .andExpect(jsonPath("$[0].name").value("Zapier"));
    }

    @Test
    @DisplayName("GET /integration-templates/{id} - encontrado -> 200")
    void getTemplate_found_returns200() throws Exception {
        IntegrationTemplateResponseDTO t = IntegrationTemplateResponseDTO.builder()
                .id(1L).type("ZAPIER").name("Zapier").build();
        when(templateService.getTemplateById(1L)).thenReturn(Optional.of(t));

        mockMvc.perform(get("/api/webhooks/integration-templates/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.type").value("ZAPIER"));
    }

    @Test
    @DisplayName("GET /integration-templates/{id} - no encontrado -> 404")
    void getTemplate_notFound_returns404() throws Exception {
        when(templateService.getTemplateById(999L)).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/webhooks/integration-templates/999"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("POST /integration-templates/{id}/activate - sin usuario -> 401")
    void activate_withoutUser_returns401() throws Exception {
        when(currentUserProvider.getCurrentUserId()).thenReturn(Optional.empty());

        mockMvc.perform(post("/api/webhooks/integration-templates/1/activate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"https://hooks.zapier.com/1\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("POST /integration-templates/{id}/activate - ok -> 201")
    void activate_ok_returns201() throws Exception {
        when(currentUserProvider.getCurrentUserId()).thenReturn(Optional.of(10L));
        IntegrationConfig created = IntegrationConfig.builder()
                .id(1L).userId(10L).type("ZAPIER").name("Zapier (ZAPIER)")
                .config("{\"url\":\"https://hooks.zapier.com/1\",\"events\":[\"message_processed\"],\"secret\":\"***\"}")
                .active(true).createdAt(LocalDateTime.now()).updatedAt(LocalDateTime.now())
                .build();
        when(templateService.createFromTemplate(eq(1L), eq(10L), any()))
                .thenReturn(Optional.of(created));

        mockMvc.perform(post("/api/webhooks/integration-templates/1/activate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"https://hooks.zapier.com/1\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.type").value("ZAPIER"));
    }

    @Test
    @DisplayName("POST /integration-templates/{id}/activate - plantilla no existe -> 404")
    void activate_templateNotFound_returns404() throws Exception {
        when(currentUserProvider.getCurrentUserId()).thenReturn(Optional.of(10L));
        when(templateService.createFromTemplate(eq(999L), eq(10L), any()))
                .thenReturn(Optional.empty());

        mockMvc.perform(post("/api/webhooks/integration-templates/999/activate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"https://hooks.zapier.com/1\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("POST /integration-templates/{id}/activate - url vacía -> 400")
    void activate_emptyUrl_returns400() throws Exception {
        when(currentUserProvider.getCurrentUserId()).thenReturn(Optional.of(10L));

        mockMvc.perform(post("/api/webhooks/integration-templates/1/activate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }
}
