package com.tomirapaccioni.botplatform.crm.infrastructure.persistence;

import com.tomirapaccioni.botplatform.crm.domain.Lead;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LeadRepository extends JpaRepository<Lead, Long> {

    @Query("SELECT l FROM Lead l JOIN l.contact c WHERE c.userId = :userId ORDER BY l.updatedAt DESC")
    Page<Lead> findByContactUserIdOrderByUpdatedAtDesc(@Param("userId") Long userId, Pageable pageable);

    @Query("SELECT l FROM Lead l JOIN l.contact c WHERE c.userId = :userId AND l.id = :leadId")
    java.util.Optional<Lead> findByIdAndContactUserId(@Param("leadId") Long leadId, @Param("userId") Long userId);

    boolean existsByContactIdAndContactUserId(Long contactId, Long userId);
}
