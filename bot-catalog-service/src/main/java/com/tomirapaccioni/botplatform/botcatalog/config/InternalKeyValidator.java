package com.tomirapaccioni.botplatform.botcatalog.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Valida la clave interna para endpoints de comunicación entre microservicios.
 */
@Component
public class InternalKeyValidator {

    @Value("${app.internal.key:}")
    private String internalKey;

    public boolean isValid(String key) {
        if (internalKey == null || internalKey.isBlank()) return true;
        return key != null && key.equals(internalKey);
    }
}
