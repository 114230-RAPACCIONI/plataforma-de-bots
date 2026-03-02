package com.tomirapaccioni.botplatform.apikey.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("InternalKeyValidator")
class InternalKeyValidatorTest {

    private InternalKeyValidator validator;

    @Test
    @DisplayName("isValid - internalKey vacía retorna true (sin validación)")
    void isValid_emptyInternalKey_returnsTrue() {
        validator = new InternalKeyValidator();
        ReflectionTestUtils.setField(validator, "internalKey", "");

        assertThat(validator.isValid(null)).isTrue();
        assertThat(validator.isValid("any")).isTrue();
    }

    @Test
    @DisplayName("isValid - internalKey null retorna true")
    void isValid_nullInternalKey_returnsTrue() {
        validator = new InternalKeyValidator();
        ReflectionTestUtils.setField(validator, "internalKey", null);

        assertThat(validator.isValid("anything")).isTrue();
    }

    @Test
    @DisplayName("isValid - key correcta retorna true")
    void isValid_correctKey_returnsTrue() {
        validator = new InternalKeyValidator();
        ReflectionTestUtils.setField(validator, "internalKey", "secret-key");

        assertThat(validator.isValid("secret-key")).isTrue();
    }

    @Test
    @DisplayName("isValid - key incorrecta retorna false")
    void isValid_wrongKey_returnsFalse() {
        validator = new InternalKeyValidator();
        ReflectionTestUtils.setField(validator, "internalKey", "secret-key");

        assertThat(validator.isValid("wrong")).isFalse();
    }

    @Test
    @DisplayName("isValid - key null con internalKey configurada retorna false")
    void isValid_nullKeyWithConfig_returnsFalse() {
        validator = new InternalKeyValidator();
        ReflectionTestUtils.setField(validator, "internalKey", "secret-key");

        assertThat(validator.isValid(null)).isFalse();
    }
}
