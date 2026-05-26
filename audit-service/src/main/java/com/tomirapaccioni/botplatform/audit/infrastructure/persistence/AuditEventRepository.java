package com.tomirapaccioni.botplatform.audit.infrastructure.persistence;

import com.tomirapaccioni.botplatform.audit.domain.AuditEvent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;

public interface AuditEventRepository extends JpaRepository<AuditEvent, Long> {

    Page<AuditEvent> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    Page<AuditEvent> findByUserIdAndCreatedAtBetweenOrderByCreatedAtDesc(
            Long userId, Instant from, Instant to, Pageable pageable);
}
