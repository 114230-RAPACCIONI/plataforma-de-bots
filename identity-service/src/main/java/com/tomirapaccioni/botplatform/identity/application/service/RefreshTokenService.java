package com.tomirapaccioni.botplatform.identity.application.service;

import com.tomirapaccioni.botplatform.identity.domain.RefreshToken;
import com.tomirapaccioni.botplatform.identity.infrastructure.persistence.RefreshTokenRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;

/**
 * Gestor de refresh tokens persistidos (hashed). Defense in depth contra JWT robados.
 *
 * Flujos:
 *  - issue(): genera y persiste el hash junto al userId y expiracion.
 *  - validate(): chequea que el hash exista, no este revocado y no este expirado.
 *  - rotate(): revoca el viejo + genera nuevo (con misma logica que issue).
 *  - revoke(): marca el hash como revocado.
 *  - revokeAllForUser(): revoca todos los tokens del usuario (logout-all / cambio password).
 *  - purgeExpired(): job de limpieza periodico.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private final RefreshTokenRepository refreshTokenRepository;

    @Value("${jwt.refresh.expiration:604800000}")
    private long refreshExpirationMs;

    /**
     * Persiste el refresh token (hashed) asociado al userId.
     * El refresh token plain se devuelve al cliente; el hash queda en DB.
     */
    @Transactional
    public void issue(Long userId, String refreshTokenPlain) {
        if (refreshTokenPlain == null || refreshTokenPlain.isBlank() || userId == null) return;
        String hash = sha256(refreshTokenPlain);
        Instant expiresAt = Instant.now().plusMillis(refreshExpirationMs);
        RefreshToken entity = RefreshToken.builder()
                .userId(userId)
                .tokenHash(hash)
                .expiresAt(expiresAt)
                .build();
        refreshTokenRepository.save(entity);
    }

    /**
     * Devuelve true si el refresh token plain corresponde a un registro NO revocado y NO expirado.
     */
    @Transactional(readOnly = true)
    public boolean isValid(String refreshTokenPlain) {
        if (refreshTokenPlain == null || refreshTokenPlain.isBlank()) return false;
        Optional<RefreshToken> opt = refreshTokenRepository.findByTokenHash(sha256(refreshTokenPlain));
        return opt.isPresent() && opt.get().isValid();
    }

    /**
     * Rota un refresh token: revoca el viejo y persiste el nuevo. Atomico.
     */
    @Transactional
    public void rotate(Long userId, String oldRefreshTokenPlain, String newRefreshTokenPlain) {
        revoke(oldRefreshTokenPlain);
        issue(userId, newRefreshTokenPlain);
    }

    /** Revoca un refresh token (logout puntual). Idempotente. */
    @Transactional
    public void revoke(String refreshTokenPlain) {
        if (refreshTokenPlain == null || refreshTokenPlain.isBlank()) return;
        refreshTokenRepository.revokeByHash(sha256(refreshTokenPlain), Instant.now());
    }

    /** Revoca todos los refresh tokens del usuario. Usado en cambio de password / logout-all. */
    @Transactional
    public int revokeAllForUser(Long userId) {
        if (userId == null) return 0;
        int revoked = refreshTokenRepository.revokeAllByUserId(userId, Instant.now());
        log.info("Revocados {} refresh tokens del userId={}", revoked, userId);
        return revoked;
    }

    /**
     * Job de limpieza: elimina refresh tokens expirados.
     * Por default corre cada 6h (minuto 7 para evitar colision con cambios horarios).
     */
    @Scheduled(cron = "${app.refresh-token.purge-cron:0 7 */6 * * *}")
    @Transactional
    public void purgeExpired() {
        int deleted = refreshTokenRepository.deleteExpired(Instant.now());
        if (deleted > 0) {
            log.info("[refresh-token-cleanup] Eliminados {} refresh tokens expirados", deleted);
        }
    }

    /** SHA-256 hex (64 chars). Suficiente como identificador de hash sin colisiones. */
    private String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no disponible (JDK roto?)", e);
        }
    }
}
