package com.tomirapaccioni.botplatform.logging.config;

import com.tomirapaccioni.botplatform.logging.filter.CorrelationIdWebFilter;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.web.server.ServerWebExchange;

/**
 * Registra el filtro de correlation-id en aplicaciones reactivas (API Gateway).
 * Solo se carga cuando ServerWebExchange está en el classpath (WebFlux).
 */
@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.REACTIVE)
@ConditionalOnClass(ServerWebExchange.class)
public class LoggingReactiveAutoConfiguration {

    @Bean
    public CorrelationIdWebFilter correlationIdWebFilter() {
        return new CorrelationIdWebFilter();
    }
}
