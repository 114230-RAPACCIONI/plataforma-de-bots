package com.tomirapaccioni.botplatform.audit.config;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Proveedor inyectable del usuario actual desde SecurityContext.
 * Facilita testing al poder mockear en lugar de usar SecurityUtils estático.
 */
@Component
public class CurrentUserProvider {

    public Optional<Long> getCurrentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getPrincipal() == null) return Optional.empty();
        Object p = auth.getPrincipal();
        if (p instanceof Long) return Optional.of((Long) p);
        return Optional.empty();
    }
}
