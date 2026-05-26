package com.tomirapaccioni.botplatform.identity.application.service;

import com.tomirapaccioni.botplatform.identity.domain.User;

import java.util.Map;

/**
 * GDPR / right-to-be-forgotten (BLOQUE 9).
 *
 * <p>Implementa los dos derechos minimos exigidos por GDPR Art. 15 y Art. 17:
 * <ul>
 *   <li><b>Acceso (Art. 15)</b>: export en JSON de los datos personales del usuario.</li>
 *   <li><b>Olvido (Art. 17)</b>: anonimizacion del registro + revocacion de sesiones
 *       + publicacion de evento {@code user.deleted} para que el resto de
 *       microservicios borren / anonimicen sus propios datos.</li>
 * </ul>
 *
 * <p>Nota: hacemos <b>soft-delete con anonimizacion</b> en lugar de hard-delete
 * para preservar la integridad referencial (bots, subscriptions, invoices del
 * usuario referencian su id por FK). El registro pierde toda informacion
 * personal y deja de ser identificable.
 */
public interface GdprService {

    /**
     * Devuelve los datos personales del usuario en un mapa serializable a JSON.
     * No incluye password ni hashes; solo informacion que el usuario aporto.
     */
    Map<String, Object> exportPersonalData(Long userId);

    /**
     * Anonimiza la cuenta: email -> deleted_{id}@deleted.local, name/company/phone -> null,
     * status -> INACTIVE. Revoca todos los refresh tokens.
     * Publica {@code user.deleted} para que otros servicios reaccionen.
     */
    void deleteAccount(Long userId);
}
