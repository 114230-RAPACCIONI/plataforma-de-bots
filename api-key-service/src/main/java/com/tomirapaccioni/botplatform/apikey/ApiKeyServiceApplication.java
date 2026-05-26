package com.tomirapaccioni.botplatform.apikey;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class ApiKeyServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(ApiKeyServiceApplication.class, args);
    }
}
