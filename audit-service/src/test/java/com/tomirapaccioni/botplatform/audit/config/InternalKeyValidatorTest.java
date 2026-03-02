package com.tomirapaccioni.botplatform.audit.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.test.util.ReflectionTestUtils;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(MockitoExtension.class)
@DisplayName("InternalKeyValidator")
class InternalKeyValidatorTest {

    private final InternalKeyValidator validator = new InternalKeyValidator();

    @Test
    @DisplayName("isValid - clave vacía configurada -> cualquier clave válida")
    void isValid_emptyKeyConfigured_anyKeyValid() {
        // Given
        ReflectionTestUtils.setField(validator, "internalKey", "");

        // When / Then
        assertThat(validator.isValid(null)).isTrue();
        assertThat(validator.isValid("")).isTrue();
        assertThat(validator.isValid("any-key")).isTrue();
    }

    @Test
    @DisplayName("isValid - clave configurada -> solo coincide")
    void isValid_keyConfigured_onlyMatchingValid() {
        // Given
        ReflectionTestUtils.setField(validator, "internalKey", "secret-key");

        // When / Then
        assertThat(validator.isValid("secret-key")).isTrue();
        assertThat(validator.isValid("wrong-key")).isFalse();
        assertThat(validator.isValid(null)).isFalse();
        assertThat(validator.isValid("")).isFalse();
    }

    @Test
    @DisplayName("isValid - internalKey null -> cualquier clave válida")
    void isValid_nullKeyConfigured_anyKeyValid() {
        // Given
        ReflectionTestUtils.setField(validator, "internalKey", null);

        // When / Then
        assertThat(validator.isValid("any")).isTrue();
    }
}
