package com.tomirapaccioni.botplatform.audit.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Validador de la clave interna X-Internal-Key para endpoints internos.
 * Extrae la lógica de validación del controller para mejorar testabilidad.
 */
@Component
public class InternalKeyValidator {

    @Value("${app.internal.key:}")
    private String internalKey;

    /**
     * Valida si la clave proporcionada es correcta.
     * Si app.internal.key está vacío, cualquier clave es válida (modo desarrollo).
     */
    public boolean isValid(String key) {
        if (internalKey == null || internalKey.isBlank()) return true;
        return key != null && key.equals(internalKey);
    }
}
