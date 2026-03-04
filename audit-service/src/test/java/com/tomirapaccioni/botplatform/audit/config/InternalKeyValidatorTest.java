package com.tomirapaccioni.botplatform.audit.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.test.util.ReflectionTestUtils;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.env.Environment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("InternalKeyValidator")
class InternalKeyValidatorTest {

    @Mock
    private Environment environment;

    private InternalKeyValidator validator;

    @Test
    @DisplayName("isValid - dev: clave vacía configurada -> cualquier clave válida")
    void isValid_emptyKeyConfigured_anyKeyValid() {
        when(environment.getActiveProfiles()).thenReturn(new String[]{});
        validator = new InternalKeyValidator(environment);
        ReflectionTestUtils.setField(validator, "internalKey", "");

        assertThat(validator.isValid(null)).isTrue();
        assertThat(validator.isValid("")).isTrue();
        assertThat(validator.isValid("any-key")).isTrue();
    }

    @Test
    @DisplayName("isValid - clave configurada -> solo coincide")
    void isValid_keyConfigured_onlyMatchingValid() {
        when(environment.getActiveProfiles()).thenReturn(new String[]{});
        validator = new InternalKeyValidator(environment);
        ReflectionTestUtils.setField(validator, "internalKey", "secret-key");

        assertThat(validator.isValid("secret-key")).isTrue();
        assertThat(validator.isValid("wrong-key")).isFalse();
        assertThat(validator.isValid(null)).isFalse();
        assertThat(validator.isValid("")).isFalse();
    }

    @Test
    @DisplayName("isValid - dev: internalKey null -> cualquier clave válida")
    void isValid_nullKeyConfigured_anyKeyValid() {
        when(environment.getActiveProfiles()).thenReturn(new String[]{});
        validator = new InternalKeyValidator(environment);
        ReflectionTestUtils.setField(validator, "internalKey", null);

        assertThat(validator.isValid("any")).isTrue();
    }

    @Test
    @DisplayName("isValid - prod: key configurada vacía -> rechaza")
    void isValid_prodEmptyConfiguredKey_returnsFalse() {
        when(environment.getActiveProfiles()).thenReturn(new String[]{"prod"});
        validator = new InternalKeyValidator(environment);
        ReflectionTestUtils.setField(validator, "internalKey", "");

        assertThat(validator.isValid("any")).isFalse();
        assertThat(validator.isValid(null)).isFalse();
    }

    @Test
    @DisplayName("isValid - prod: key correcta -> válido")
    void isValid_prodCorrectKey_returnsTrue() {
        when(environment.getActiveProfiles()).thenReturn(new String[]{"prod"});
        validator = new InternalKeyValidator(environment);
        ReflectionTestUtils.setField(validator, "internalKey", "secret-key");

        assertThat(validator.isValid("secret-key")).isTrue();
        assertThat(validator.isValid("wrong")).isFalse();
        assertThat(validator.isValid(null)).isFalse();
        assertThat(validator.isValid("")).isFalse();
    }
}
