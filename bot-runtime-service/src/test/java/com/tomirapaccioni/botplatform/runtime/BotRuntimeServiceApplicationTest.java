package com.tomirapaccioni.botplatform.runtime;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
@DisplayName("BotRuntimeServiceApplication")
class BotRuntimeServiceApplicationTest {

    @Test
    @DisplayName("contexto Spring carga correctamente")
    void contextLoads() {
    }
}
