package com.tomirapaccioni.botplatform.runtime.infrastructure.persistence;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("JsonMapConverter")
class JsonMapConverterTest {

    private final JsonMapConverter converter = new JsonMapConverter();

    @Test
    @DisplayName("convertToDatabaseColumn con map válido retorna JSON")
    void convertToDatabaseColumn_mapValido_retornaJson() {
        Map<String, Object> map = Map.of("key", "value", "num", 42);

        String result = converter.convertToDatabaseColumn(map);

        assertThat(result).contains("key");
        assertThat(result).contains("value");
    }

    @Test
    @DisplayName("convertToDatabaseColumn con null retorna null")
    void convertToDatabaseColumn_null_retornaNull() {
        assertThat(converter.convertToDatabaseColumn(null)).isNull();
    }

    @Test
    @DisplayName("convertToDatabaseColumn con map vacío retorna null")
    void convertToDatabaseColumn_mapVacio_retornaNull() {
        assertThat(converter.convertToDatabaseColumn(Map.of())).isNull();
    }

    @Test
    @DisplayName("convertToEntityAttribute con JSON válido retorna Map")
    void convertToEntityAttribute_jsonValido_retornaMap() {
        String json = "{\"key\":\"value\"}";

        Map<String, Object> result = converter.convertToEntityAttribute(json);

        assertThat(result).containsEntry("key", "value");
    }

    @Test
    @DisplayName("convertToEntityAttribute con null retorna HashMap vacío")
    void convertToEntityAttribute_null_retornaMapVacio() {
        Map<String, Object> result = converter.convertToEntityAttribute(null);

        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("convertToEntityAttribute con JSON inválido lanza excepción")
    void convertToEntityAttribute_jsonInvalido_lanzaExcepcion() {
        assertThatThrownBy(() -> converter.convertToEntityAttribute("invalid json"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("deserializing");
    }

    @Test
    @DisplayName("roundtrip: map -> json -> map preserva datos")
    void roundtrip_preservaDatos() {
        Map<String, Object> original = Map.of("a", 1, "b", "text");

        String json = converter.convertToDatabaseColumn(original);
        Map<String, Object> restored = converter.convertToEntityAttribute(json);

        assertThat(restored).containsEntry("a", 1);
        assertThat(restored).containsEntry("b", "text");
    }
}
