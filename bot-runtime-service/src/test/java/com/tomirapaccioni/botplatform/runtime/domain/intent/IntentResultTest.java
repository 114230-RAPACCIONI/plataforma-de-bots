package com.tomirapaccioni.botplatform.runtime.domain.intent;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("IntentResult")
class IntentResultTest {

    @Test
    @DisplayName("success crea resultado exitoso")
    void success_creaResultadoExitoso() {
        Intent intent = Intent.builder().name("GREETING").requiresConfirmation(false).build();

        IntentResult result = IntentResult.success(intent, "AI");

        assertThat(result.getSuccess()).isTrue();
        assertThat(result.getPrimaryIntent()).isEqualTo(intent);
        assertThat(result.getDetectionMethod()).isEqualTo("AI");
        assertThat(result.getRequiresConfirmation()).isFalse();
    }

    @Test
    @DisplayName("success con intent requiresConfirmation true")
    void success_intentRequiresConfirmation() {
        Intent intent = Intent.builder().name("CONFIRM").requiresConfirmation(true).build();

        IntentResult result = IntentResult.success(intent, "AI");

        assertThat(result.getRequiresConfirmation()).isTrue();
    }

    @Test
    @DisplayName("failure crea resultado fallido")
    void failure_creaResultadoFallido() {
        IntentResult result = IntentResult.failure("Error de detección");

        assertThat(result.getSuccess()).isFalse();
        assertThat(result.getErrorMessage()).isEqualTo("Error de detección");
    }
}
