package com.tomirapaccioni.botplatform.apikey.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.env.Environment;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("InternalKeyValidator")
class InternalKeyValidatorTest {

    @Mock
    private Environment environment;

    private InternalKeyValidator validator;

    @Test
    @DisplayName("isValid - internalKey vacía retorna true (dev)")
    void isValid_emptyInternalKey_returnsTrue() {
        when(environment.getActiveProfiles()).thenReturn(new String[]{});
        validator = new InternalKeyValidator(environment);
        ReflectionTestUtils.setField(validator, "internalKey", "");

        assertThat(validator.isValid(null)).isTrue();
        assertThat(validator.isValid("any")).isTrue();
    }

    @Test
    @DisplayName("isValid - internalKey null retorna true (dev)")
    void isValid_nullInternalKey_returnsTrue() {
        when(environment.getActiveProfiles()).thenReturn(new String[]{});
        validator = new InternalKeyValidator(environment);
        ReflectionTestUtils.setField(validator, "internalKey", null);

        assertThat(validator.isValid("anything")).isTrue();
    }

    @Test
    @DisplayName("isValid - key correcta retorna true")
    void isValid_correctKey_returnsTrue() {
        when(environment.getActiveProfiles()).thenReturn(new String[]{});
        validator = new InternalKeyValidator(environment);
        ReflectionTestUtils.setField(validator, "internalKey", "secret-key");

        assertThat(validator.isValid("secret-key")).isTrue();
    }

    @Test
    @DisplayName("isValid - key incorrecta retorna false")
    void isValid_wrongKey_returnsFalse() {
        when(environment.getActiveProfiles()).thenReturn(new String[]{});
        validator = new InternalKeyValidator(environment);
        ReflectionTestUtils.setField(validator, "internalKey", "secret-key");

        assertThat(validator.isValid("wrong")).isFalse();
    }

    @Test
    @DisplayName("isValid - key null con internalKey configurada retorna false")
    void isValid_nullKeyWithConfig_returnsFalse() {
        when(environment.getActiveProfiles()).thenReturn(new String[]{});
        validator = new InternalKeyValidator(environment);
        ReflectionTestUtils.setField(validator, "internalKey", "secret-key");

        assertThat(validator.isValid(null)).isFalse();
    }

    @Test
    @DisplayName("isValid - prod: internalKey vacía retorna false")
    void isValid_prodEmptyKey_returnsFalse() {
        when(environment.getActiveProfiles()).thenReturn(new String[]{"prod"});
        validator = new InternalKeyValidator(environment);
        ReflectionTestUtils.setField(validator, "internalKey", "");

        assertThat(validator.isValid("any")).isFalse();
    }
}
