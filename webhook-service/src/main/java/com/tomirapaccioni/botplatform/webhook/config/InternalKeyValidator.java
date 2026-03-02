package com.tomirapaccioni.botplatform.webhook.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class InternalKeyValidator {

    @Value("${app.internal.key:}")
    private String internalKey;

    public boolean isValid(String providedKey) {
        if (internalKey == null || internalKey.isBlank()) return true;
        return providedKey != null && providedKey.equals(internalKey);
    }
}

