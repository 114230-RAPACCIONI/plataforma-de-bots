package com.tomirapaccioni.botplatform.notification.infrastructure.persistence;

import com.tomirapaccioni.botplatform.notification.domain.NotificationRecord;
import com.tomirapaccioni.botplatform.notification.domain.NotificationStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface NotificationRecordRepository extends JpaRepository<NotificationRecord, Long> {

    Optional<NotificationRecord> findByIdempotencyKey(String idempotencyKey);
}
