package com.tomirapaccioni.botplatform.analytics.infrastructure.persistence;

import com.tomirapaccioni.botplatform.analytics.domain.UsageAggregate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Optional;

public interface UsageAggregateRepository extends JpaRepository<UsageAggregate, Long> {

    Optional<UsageAggregate> findByUserIdAndBotIdAndAggregateDate(Long userId, String botId, LocalDate aggregateDate);

    /** Suma de message_count para un usuario en un rango de fechas (todos los bots). */
    @Query("SELECT COALESCE(SUM(u.messageCount), 0) FROM UsageAggregate u WHERE u.userId = :userId AND u.aggregateDate BETWEEN :from AND :to")
    long sumMessageCountByUserIdAndDateBetween(@Param("userId") Long userId, @Param("from") LocalDate from, @Param("to") LocalDate to);

    /** Suma de message_count para un usuario y bot en un rango de fechas. */
    @Query("SELECT COALESCE(SUM(u.messageCount), 0) FROM UsageAggregate u WHERE u.userId = :userId AND u.botId = :botId AND u.aggregateDate BETWEEN :from AND :to")
    long sumMessageCountByUserIdAndBotIdAndDateBetween(@Param("userId") Long userId, @Param("botId") String botId, @Param("from") LocalDate from, @Param("to") LocalDate to);

    /** Suma de totalLatencyMs para un usuario y bot en un rango de fechas. */
    @Query("SELECT COALESCE(SUM(u.totalLatencyMs), 0) FROM UsageAggregate u WHERE u.userId = :userId AND u.botId = :botId AND u.aggregateDate BETWEEN :from AND :to")
    long sumTotalLatencyMsByUserIdAndBotIdAndDateBetween(@Param("userId") Long userId, @Param("botId") String botId, @Param("from") LocalDate from, @Param("to") LocalDate to);
}
