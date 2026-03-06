package com.tomirapaccioni.botplatform.webhook.repository;

import com.tomirapaccioni.botplatform.webhook.domain.IntegrationTemplate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface IntegrationTemplateRepository extends JpaRepository<IntegrationTemplate, Long> {

    List<IntegrationTemplate> findByActiveTrueOrderByTypeAsc();

    Optional<IntegrationTemplate> findByIdAndActiveTrue(Long id);

    Optional<IntegrationTemplate> findByTypeAndActiveTrue(String type);
}
