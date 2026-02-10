package com.tomirapaccioni.botplatform.runtime.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Data
@Configuration
@ConfigurationProperties(prefix = "openai")
public class OpenAIConfig {
    private String apiKey;
    private String model = "gpt-3.5-turbo";
    private Double temperature = 0.7;
    private Integer maxTokens = 500;
    private Integer timeout = 30;
    private String baseUrl = "https://api.openai.com/v1";

    public boolean isValid() {
        return apiKey != null && !apiKey.isBlank();
    }
}
