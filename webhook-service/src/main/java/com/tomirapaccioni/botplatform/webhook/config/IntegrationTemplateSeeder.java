package com.tomirapaccioni.botplatform.webhook.config;

import com.tomirapaccioni.botplatform.webhook.domain.IntegrationTemplate;
import com.tomirapaccioni.botplatform.webhook.repository.IntegrationTemplateRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Carga plantillas iniciales si la tabla está vacía.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@Profile("!test")
public class IntegrationTemplateSeeder implements ApplicationRunner {

    private final IntegrationTemplateRepository repository;

    @Override
    public void run(ApplicationArguments args) {
        if (repository.count() > 0) return;
        seedTemplates();
    }

    private void seedTemplates() {
        repository.save(IntegrationTemplate.builder()
                .type("ZAPIER")
                .name("Zapier")
                .description("Conecta tu bot con +5000 apps (Gmail, Slack, Sheets, etc.) mediante Zapier.")
                .documentationUrl("https://zapier.com/help/create/code-webhooks/trigger-zaps-from-webhooks")
                .defaultEvents("[\"message_processed\",\"limit_reached\",\"bot_published\"]")
                .active(true)
                .build());
        repository.save(IntegrationTemplate.builder()
                .type("SLACK")
                .name("Slack")
                .description("Recibe notificaciones de eventos del bot en un canal de Slack.")
                .documentationUrl("https://api.slack.com/messaging/webhooks")
                .defaultEvents("[\"message_processed\",\"limit_reached\"]")
                .active(true)
                .build());
        log.info("Plantillas de integración cargadas: ZAPIER, SLACK");
    }
}
