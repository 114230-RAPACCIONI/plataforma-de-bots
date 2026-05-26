package com.tomirapaccioni.botplatform.runtime;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.amqp.RabbitAutoConfiguration;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling
@SpringBootApplication(exclude = { RabbitAutoConfiguration.class })
public class BotRuntimeServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(BotRuntimeServiceApplication.class, args);
    }
}
