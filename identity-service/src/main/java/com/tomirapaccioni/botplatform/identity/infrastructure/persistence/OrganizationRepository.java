package com.tomirapaccioni.botplatform.identity.infrastructure.persistence;

import com.tomirapaccioni.botplatform.identity.domain.Organization;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface OrganizationRepository extends JpaRepository<Organization, Long> {

    Optional<Organization> findBySlug(String slug);

    boolean existsBySlug(String slug);
}
