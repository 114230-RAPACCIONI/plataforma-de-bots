package com.tomirapaccioni.botplatform.runtime.config;

import com.tomirapaccioni.botplatform.runtime.application.service.ActionService;
import com.tomirapaccioni.botplatform.runtime.infrastructure.action.AIResponseAction;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

import jakarta.annotation.PostConstruct;

@Slf4j
@Configuration
@RequiredArgsConstructor
public class RuntimeConfig {

    private final ActionService actionService;
    private final AIResponseAction aiResponseAction;

    @Bean
    public RestTemplate restTemplate() {
        return new RestTemplate();
    }

    @PostConstruct
    public void registerActions() {
        actionService.registerAction(aiResponseAction);
        log.info("Registrada acción: AI_RESPONSE");
    }
}
