package com.tomirapaccioni.botplatform.payment.infrastructure.security;

import com.tomirapaccioni.botplatform.payment.application.port.CurrentUserProvider;
import org.springframework.stereotype.Component;

@Component
public class SecurityContextCurrentUserProvider implements CurrentUserProvider {

    @Override
    public Long getCurrentUserId() {
        return SecurityUtils.getCurrentUserId();
    }
}
