package com.tomirapaccioni.botplatform.webhook.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "app.webhook")
public class WebhookRetryProperties {
    private int maxRetries = 5;
    private int initialRetrySeconds = 30;
}

