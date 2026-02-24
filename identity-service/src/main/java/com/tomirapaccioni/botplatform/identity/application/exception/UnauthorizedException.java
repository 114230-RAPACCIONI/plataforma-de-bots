package com.tomirapaccioni.botplatform.identity.application.exception;

/**
 * Indica que las credenciales o el token son inválidos o han expirado.
 * El GlobalExceptionHandler devuelve 401 para esta excepción.
 */
public class UnauthorizedException extends RuntimeException {

    public UnauthorizedException(String message) {
        super(message);
    }
}
