package com.tomirapaccioni.botplatform.runtime.application.port;

/**
 * Puerto para obtener el usuario actual del contexto de seguridad.
 * Permite inyección y mocking en tests.
 */
public interface SecurityContextProvider {
    Long getCurrentUserId();
}
