package com.tomirapaccioni.botplatform.notification.infrastructure.retry;

/**
 * Abstracción para pausas entre reintentos. Permite inyectar implementaciones
 * en tests (delay 0) sin usar Thread.sleep directamente en la lógica de negocio.
 */
@FunctionalInterface
public interface Sleeper {

    void sleep(long millis) throws InterruptedException;

    /**
     * Implementación real que usa Thread.sleep.
     */
    static Sleeper system() {
        return Thread::sleep;
    }
}
