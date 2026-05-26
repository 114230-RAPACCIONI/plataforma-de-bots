package com.tomirapaccioni.botplatform.analytics.infrastructure.persistence;

import com.tomirapaccioni.botplatform.analytics.domain.IntentStats;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface IntentStatsRepository extends JpaRepository<IntentStats, Long> {

    Optional<IntentStats> findByUserIdAndBotIdAndAggregateDateAndIntent(Long userId, String botId, LocalDate aggregateDate, String intent);

    @Query("SELECT i.intent FROM IntentStats i WHERE i.userId = :userId AND i.botId = :botId AND i.aggregateDate BETWEEN :from AND :to GROUP BY i.intent ORDER BY SUM(i.count) DESC")
    List<String> findTopIntentNamesByUserIdAndBotIdAndDateBetween(
            @Param("userId") Long userId,
            @Param("botId") String botId,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to);
}
