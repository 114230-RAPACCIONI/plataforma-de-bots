package com.tomirapaccioni.botplatform.runtime.infrastructure.security;

import com.tomirapaccioni.botplatform.runtime.application.port.SecurityContextProvider;
import org.springframework.stereotype.Component;

@Component
public class SecurityContextProviderImpl implements SecurityContextProvider {

    @Override
    public Long getCurrentUserId() {
        return SecurityUtils.getCurrentUserId();
    }
}
