package com.tomirapaccioni.botplatform.runtime.domain.action;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ActionResult")
class ActionResultTest {

    @Test
    @DisplayName("success builder crea resultado exitoso")
    void success_creaExitoso() {
        ActionResult result = ActionResult.success("Mensaje").build();

        assertThat(result.getSuccess()).isTrue();
        assertThat(result.getMessage()).isEqualTo("Mensaje");
        assertThat(result.getRequiresMoreInfo()).isFalse();
    }

    @Test
    @DisplayName("success con data y errorCode")
    void success_conData() {
        ActionResult result = ActionResult.success("OK")
                .data(null)
                .errorCode("NONE")
                .build();

        assertThat(result.getSuccess()).isTrue();
        assertThat(result.getErrorCode()).isEqualTo("NONE");
    }

    @Test
    @DisplayName("failure builder crea resultado fallido")
    void failure_creaFallido() {
        ActionResult result = ActionResult.failure("Error").build();

        assertThat(result.getSuccess()).isFalse();
        assertThat(result.getErrorMessage()).isEqualTo("Error");
        assertThat(result.getRequiresMoreInfo()).isFalse();
    }

    @Test
    @DisplayName("failure con errorCode")
    void failure_conErrorCode() {
        ActionResult result = ActionResult.failure("Error").errorCode("AI_ERROR").build();

        assertThat(result.getErrorCode()).isEqualTo("AI_ERROR");
    }
}
