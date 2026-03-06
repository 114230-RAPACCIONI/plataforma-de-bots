package com.tomirapaccioni.botplatform.subscription.infrastructure.persistence;

import com.tomirapaccioni.botplatform.subscription.domain.Subscription;
import com.tomirapaccioni.botplatform.contracts.SubscriptionPlan;
import com.tomirapaccioni.botplatform.subscription.domain.SubscriptionStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface SubscriptionRepository extends JpaRepository<Subscription, Long> {

    Optional<Subscription> findByUserId(Long userId);

    List<Subscription> findAllByUserId(Long userId);

    boolean existsByUserId(Long userId);

    List<Subscription> findByStatusAndNextBillingDateLessThanEqual(SubscriptionStatus status, LocalDateTime currentDate);

    @Query("SELECT s FROM Subscription s WHERE ( :userId IS NULL OR s.userId = :userId ) AND ( :status IS NULL OR s.status = :status ) AND ( :plan IS NULL OR s.plan = :plan )")
    Page<Subscription> findAllForAdmin(@Param("userId") Long userId, @Param("status") SubscriptionStatus status, @Param("plan") SubscriptionPlan plan, Pageable pageable);
}
