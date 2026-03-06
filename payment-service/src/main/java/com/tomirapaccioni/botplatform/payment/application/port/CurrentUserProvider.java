package com.tomirapaccioni.botplatform.payment.application.port;

/**
 * Puerto para obtener el usuario actual autenticado.
 * Permite inyección y mockeo en tests.
 */
public interface CurrentUserProvider {

    /**
     * @return userId del usuario autenticado, o null si no hay sesión
     */
    Long getCurrentUserId();
}
