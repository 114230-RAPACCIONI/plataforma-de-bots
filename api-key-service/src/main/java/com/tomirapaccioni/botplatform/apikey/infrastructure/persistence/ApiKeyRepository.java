package com.tomirapaccioni.botplatform.apikey.infrastructure.persistence;

import com.tomirapaccioni.botplatform.apikey.domain.ApiKey;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ApiKeyRepository extends JpaRepository<ApiKey, Long> {

    Optional<ApiKey> findByKeyHash(String keyHash);

    List<ApiKey> findByUserId(Long userId);

    List<ApiKey> findByUserIdAndOrganizationIdIsNull(Long userId);

    List<ApiKey> findByOrganizationId(Long organizationId);

    boolean existsByKeyHash(String keyHash);
}
