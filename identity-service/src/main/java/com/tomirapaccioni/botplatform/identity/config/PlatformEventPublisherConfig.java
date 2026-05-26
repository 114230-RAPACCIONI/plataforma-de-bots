package com.tomirapaccioni.botplatform.identity.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tomirapaccioni.botplatform.identity.application.port.PlatformEventPublisher;
import com.tomirapaccioni.botplatform.identity.infrastructure.messaging.NoOpPlatformEventPublisher;
import com.tomirapaccioni.botplatform.identity.infrastructure.messaging.RabbitPlatformEventPublisher;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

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
