package com.tomirapaccioni.botplatform.webhook.repository;

import com.tomirapaccioni.botplatform.webhook.domain.IntegrationConfig;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface IntegrationConfigRepository extends JpaRepository<IntegrationConfig, Long> {

    List<IntegrationConfig> findByUserIdOrderByCreatedAtDesc(Long userId);

    List<IntegrationConfig> findByUserIdAndTypeAndActiveTrue(Long userId, String type);

    boolean existsByIdAndUserId(Long id, Long userId);
}
