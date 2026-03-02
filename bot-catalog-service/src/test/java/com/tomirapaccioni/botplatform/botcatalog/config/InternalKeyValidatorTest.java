package com.tomirapaccioni.botplatform.botcatalog.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("InternalKeyValidator")
class InternalKeyValidatorTest {

    private final InternalKeyValidator validator = new InternalKeyValidator();

    @Test
    @DisplayName("isValid - internalKey null retorna true")
    void isValid_nullInternalKey_returnsTrue() {
        ReflectionTestUtils.setField(validator, "internalKey", null);
        assertThat(validator.isValid(null)).isTrue();
        assertThat(validator.isValid("any")).isTrue();
    }

    @Test
    @DisplayName("isValid - internalKey vacío retorna true")
    void isValid_emptyInternalKey_returnsTrue() {
        ReflectionTestUtils.setField(validator, "internalKey", "");
        assertThat(validator.isValid(null)).isTrue();
    }

    @Test
    @DisplayName("isValid - key correcta retorna true")
    void isValid_correctKey_returnsTrue() {
        ReflectionTestUtils.setField(validator, "internalKey", "secret-key");
        assertThat(validator.isValid("secret-key")).isTrue();
    }

    @Test
    @DisplayName("isValid - key incorrecta retorna false")
    void isValid_wrongKey_returnsFalse() {
        ReflectionTestUtils.setField(validator, "internalKey", "secret-key");
        assertThat(validator.isValid("wrong")).isFalse();
    }

    @Test
    @DisplayName("isValid - key null con internalKey configurado retorna false")
    void isValid_nullKeyWithConfig_returnsFalse() {
        ReflectionTestUtils.setField(validator, "internalKey", "secret-key");
        assertThat(validator.isValid(null)).isFalse();
    }
}
