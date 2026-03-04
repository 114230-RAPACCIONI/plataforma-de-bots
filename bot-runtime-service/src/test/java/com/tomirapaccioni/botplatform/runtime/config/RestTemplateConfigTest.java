package com.tomirapaccioni.botplatform.runtime.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.web.client.RestTemplate;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("RestTemplateConfig")
class RestTemplateConfigTest {

    @Test
    @DisplayName("restTemplate bean crea RestTemplate")
    void restTemplate_creaInstancia() {
        RestTemplateConfig config = new RestTemplateConfig();
        RestTemplate restTemplate = config.restTemplate(new RestTemplateBuilder(), 5, 15);

        assertThat(restTemplate).isNotNull();
    }
}
