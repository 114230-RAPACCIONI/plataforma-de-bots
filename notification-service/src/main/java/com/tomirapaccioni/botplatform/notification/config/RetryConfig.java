package com.tomirapaccioni.botplatform.notification.config;

import com.tomirapaccioni.botplatform.notification.infrastructure.retry.Sleeper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RetryConfig {

    @Bean
    public Sleeper sleeper() {
        return Sleeper.system();
    }
}
