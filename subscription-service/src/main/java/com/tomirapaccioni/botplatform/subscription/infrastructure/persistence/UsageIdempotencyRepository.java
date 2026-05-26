package com.tomirapaccioni.botplatform.subscription.infrastructure.persistence;

import com.tomirapaccioni.botplatform.subscription.domain.UsageIdempotencyRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UsageIdempotencyRepository extends JpaRepository<UsageIdempotencyRecord, Long> {

    Optional<UsageIdempotencyRecord> findByIdempotencyKey(String idempotencyKey);

    boolean existsByIdempotencyKey(String idempotencyKey);

    boolean existsByUserIdAndIdempotencyKey(Long userId, String idempotencyKey);
}
