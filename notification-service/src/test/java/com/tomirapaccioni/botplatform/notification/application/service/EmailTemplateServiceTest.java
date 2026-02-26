package com.tomirapaccioni.botplatform.notification.application.service;

import com.tomirapaccioni.botplatform.notification.application.dto.EmailContent;
import com.tomirapaccioni.botplatform.notification.domain.NotificationType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class EmailTemplateServiceTest {

    @Autowired
    private EmailTemplateService emailTemplateService;

    @Test
    void render_verifyEmail_containsNameAndLink() {
        Map<String, Object> vars = Map.of(
            "name", "Test User",
            "verificationUrl", "https://app.example.com/verify?token=abc"
        );
        EmailContent content = emailTemplateService.render(NotificationType.VERIFY_EMAIL, vars);
        assertThat(content.getSubject()).isEqualTo("Verifica tu email - Bot Platform");
        assertThat(content.getHtmlBody()).contains("Test User");
        assertThat(content.getHtmlBody()).contains("https://app.example.com/verify?token=abc");
        assertThat(content.getHtmlBody()).containsIgnoringCase("Verificar"); // botón "Verificar mi email"
    }

    @Test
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
}
