package com.tomirapaccioni.botplatform.runtime.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("OpenAIConfig")
class OpenAIConfigTest {

    @Test
    @DisplayName("isValid retorna false cuando apiKey null")
    void isValid_apiKeyNull_retornaFalse() {
        OpenAIConfig config = new OpenAIConfig();
        assertThat(config.isValid()).isFalse();
    }

    @Test
    @DisplayName("isValid retorna false cuando apiKey blank")
    void isValid_apiKeyBlank_retornaFalse() {
        OpenAIConfig config = new OpenAIConfig();
        config.setApiKey("   ");
        assertThat(config.isValid()).isFalse();
    }

    @Test
    @DisplayName("isValid retorna true cuando apiKey configurada")
    void isValid_apiKeyConfigurada_retornaTrue() {
        OpenAIConfig config = new OpenAIConfig();
        config.setApiKey("sk-xxx");
        assertThat(config.isValid()).isTrue();
    }

    @Test
    @DisplayName("valores por defecto")
    void valoresPorDefecto() {
        OpenAIConfig config = new OpenAIConfig();
        assertThat(config.getModel()).isEqualTo("gpt-3.5-turbo");
        assertThat(config.getTemperature()).isEqualTo(0.7);
        assertThat(config.getMaxTokens()).isEqualTo(500);
        assertThat(config.getBaseUrl()).isEqualTo("https://api.openai.com/v1");
    }
}
