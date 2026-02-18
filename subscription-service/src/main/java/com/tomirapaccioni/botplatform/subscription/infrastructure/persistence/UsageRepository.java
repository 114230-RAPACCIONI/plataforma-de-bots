package com.tomirapaccioni.botplatform.subscription.infrastructure.persistence;

import com.tomirapaccioni.botplatform.subscription.domain.Usage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.YearMonth;
import java.util.Optional;

public interface UsageRepository extends JpaRepository<Usage, Long> {

    Optional<Usage> findByUserIdAndPeriodYearAndPeriodMonth(Long userId, Integer periodYear, Integer periodMonth);

    default Optional<Usage> findCurrentPeriodUsage(Long userId) {
        YearMonth current = YearMonth.now();
        return findByUserIdAndPeriodYearAndPeriodMonth(userId, current.getYear(), current.getMonthValue());
    }

    @Query("SELECT COALESCE(u.messageCount, 0) FROM Usage u " +
           "WHERE u.userId = :userId AND u.periodYear = :year AND u.periodMonth = :month")
    Integer getMessageCountForPeriod(@Param("userId") Long userId, @Param("year") int year, @Param("month") int month);
}
