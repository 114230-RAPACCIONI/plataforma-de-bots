package com.tomirapaccioni.botplatform.apikey.infrastructure.persistence;

import com.tomirapaccioni.botplatform.apikey.domain.ApiKey;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ApiKeyRepository extends JpaRepository<ApiKey, Long> {

    Optional<ApiKey> findByKeyHash(String keyHash);

    /**
     * Devuelve solo las API keys que comparten el mismo prefijo (tipicamente 0 o 1).
     * Usado para evitar el findAll() + BCrypt loop completo en cada validacion.
     */
    List<ApiKey> findByKeyPrefix(String keyPrefix);

    /** Keys legacy sin prefix (fallback de compatibilidad). */
    List<ApiKey> findByKeyPrefixIsNull();

    List<ApiKey> findByUserId(Long userId);

    List<ApiKey> findByUserIdAndOrganizationIdIsNull(Long userId);

    List<ApiKey> findByOrganizationId(Long organizationId);

    boolean existsByKeyHash(String keyHash);
}
