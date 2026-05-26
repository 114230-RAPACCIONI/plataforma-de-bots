package com.tomirapaccioni.botplatform.runtime.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tomirapaccioni.botplatform.runtime.application.port.PlatformEventPublisher;
import com.tomirapaccioni.botplatform.runtime.infrastructure.messaging.NoOpPlatformEventPublisher;
import com.tomirapaccioni.botplatform.runtime.infrastructure.messaging.RabbitPlatformEventPublisher;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Garantiza que siempre exista un bean {@link PlatformEventPublisher}: Rabbit si hay {@link RabbitTemplate}, si no NoOp.
 * Evita que los tests de integración fallen por falta de bean cuando Rabbit no está habilitado.
 */
@Configuration
public class PlatformEventPublisherConfig {

    @Bean
    @ConditionalOnBean(RabbitTemplate.class)
    public PlatformEventPublisher rabbitPlatformEventPublisher(RabbitTemplate rabbitTemplate, ObjectMapper objectMapper) {
        return new RabbitPlatformEventPublisher(rabbitTemplate, objectMapper);
    }

    @Bean
    @ConditionalOnMissingBean(PlatformEventPublisher.class)
    public PlatformEventPublisher noOpPlatformEventPublisher() {
        return new NoOpPlatformEventPublisher();
    }
}
