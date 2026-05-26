package com.tomirapaccioni.botplatform.crm.infrastructure.persistence;

import com.tomirapaccioni.botplatform.crm.domain.CustomFieldDefinition;
import com.tomirapaccioni.botplatform.crm.domain.CustomFieldScope;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CustomFieldDefinitionRepository extends JpaRepository<CustomFieldDefinition, Long> {

    List<CustomFieldDefinition> findByUserIdAndScopeOrderByPositionAsc(Long userId, CustomFieldScope scope);

    Optional<CustomFieldDefinition> findByIdAndUserId(Long id, Long userId);

    boolean existsByUserIdAndScopeAndFieldKey(Long userId, CustomFieldScope scope, String fieldKey);

    Optional<CustomFieldDefinition> findByUserIdAndScopeAndFieldKey(Long userId, CustomFieldScope scope, String fieldKey);
}
