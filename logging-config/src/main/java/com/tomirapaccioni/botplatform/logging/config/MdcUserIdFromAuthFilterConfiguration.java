package com.tomirapaccioni.botplatform.logging.config;

import com.tomirapaccioni.botplatform.logging.filter.MdcUserIdFromAuthFilter;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.core.Ordered;

/**
 * Registra el filtro que pone userId en MDC desde SecurityContext (JWT).
 * Solo se carga cuando Spring Security está en el classpath.
 */
@AutoConfiguration
@ConditionalOnClass(name = "org.springframework.security.core.context.SecurityContextHolder")
public class MdcUserIdFromAuthFilterConfiguration {

    @Bean
    public FilterRegistrationBean<MdcUserIdFromAuthFilter> mdcUserIdFromAuthFilterRegistration() {
        FilterRegistrationBean<MdcUserIdFromAuthFilter> registration = new FilterRegistrationBean<>(new MdcUserIdFromAuthFilter());
        registration.setOrder(Ordered.LOWEST_PRECEDENCE);
        registration.addUrlPatterns("/*");
        return registration;
    }
}
