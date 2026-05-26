package com.tomirapaccioni.botplatform.notification.application.service;

import com.tomirapaccioni.botplatform.notification.application.dto.EmailContent;
import com.tomirapaccioni.botplatform.notification.domain.NotificationType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class EmailTemplateServiceTest {

    @Autowired
    private EmailTemplateService emailTemplateService;

    @Test
    @DisplayName("render VERIFY_EMAIL - contiene name y link")
    void render_verifyEmail_containsNameAndLink() {
        Map<String, Object> vars = Map.of(
            "name", "Test User",
            "verificationUrl", "https://app.example.com/verify?token=abc"
        );
        EmailContent content = emailTemplateService.render(NotificationType.VERIFY_EMAIL, vars);
        assertThat(content.getSubject()).isEqualTo("Verifica tu email - Bot Platform");
        assertThat(content.getHtmlBody()).contains("Test User");
        assertThat(content.getHtmlBody()).contains("https://app.example.com/verify?token=abc");
        assertThat(content.getHtmlBody()).containsIgnoringCase("Verificar");
    }

    @Test
    @DisplayName("render RESET_PASSWORD - contiene name y resetUrl")
    void render_resetPassword_containsNameAndResetUrl() {
        Map<String, Object> vars = Map.of(
            "name", "Jane",
            "resetUrl", "https://app.example.com/reset-password?token=xyz"
        );
        EmailContent content = emailTemplateService.render(NotificationType.RESET_PASSWORD, vars);
        assertThat(content.getSubject()).isEqualTo("Restablecer contraseña - Bot Platform");
        assertThat(content.getHtmlBody()).contains("Jane");
        assertThat(content.getHtmlBody()).contains("https://app.example.com/reset-password?token=xyz");
    }

    @Test
    @DisplayName("render WELCOME - subject correcto")
    void render_welcome_correctSubject() {
        Map<String, Object> vars = Map.of("name", "Alice", "dashboardUrl", "https://app.com/dash");
        EmailContent content = emailTemplateService.render(NotificationType.WELCOME, vars);
        assertThat(content.getSubject()).isEqualTo("¡Bienvenido a Bot Platform!");
        assertThat(content.getHtmlBody()).contains("Alice");
    }

    @Test
    @DisplayName("render MESSAGE_LIMIT - limitReached false -> advertencia")
    void render_messageLimit_limitNotReached_advertenciaSubject() {
        Map<String, Object> vars = Map.of(
            "name", "User",
            "limitReached", false,
            "usagePercentage", 80.0
        );
        EmailContent content = emailTemplateService.render(NotificationType.MESSAGE_LIMIT, vars);
        assertThat(content.getSubject()).isEqualTo("Advertencia: Cerca del límite de mensajes - Bot Platform");
    }

    @Test
    @DisplayName("render MESSAGE_LIMIT - limitReached true -> límite alcanzado")
    void render_messageLimit_limitReached_subject() {
        Map<String, Object> vars = Map.of(
            "name", "User",
            "limitReached", true,
            "usagePercentage", 100.0
        );
        EmailContent content = emailTemplateService.render(NotificationType.MESSAGE_LIMIT, vars);
        assertThat(content.getSubject()).isEqualTo("Límite de mensajes alcanzado - Bot Platform");
    }

    @Test
    @DisplayName("getSubjectFor - devuelve subject sin renderizar plantilla")
    void getSubjectFor_returnsSubjectWithoutRendering() {
        Map<String, Object> vars = Map.of("limitReached", true);
        String subject = emailTemplateService.getSubjectFor(NotificationType.MESSAGE_LIMIT, vars);
        assertThat(subject).isEqualTo("Límite de mensajes alcanzado - Bot Platform");
    }

    @Test
    @DisplayName("render - variables null no falla")
    void render_nullVariables_doesNotFail() {
        EmailContent content = emailTemplateService.render(NotificationType.VERIFY_EMAIL, null);
        assertThat(content.getSubject()).isEqualTo("Verifica tu email - Bot Platform");
        assertThat(content.getHtmlBody()).isNotBlank();
    }
}
