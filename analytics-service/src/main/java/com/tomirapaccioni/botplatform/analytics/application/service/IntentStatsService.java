package com.tomirapaccioni.botplatform.analytics.application.service;

import com.tomirapaccioni.botplatform.analytics.domain.IntentStats;
import com.tomirapaccioni.botplatform.analytics.infrastructure.persistence.IntentStatsRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class IntentStatsService {

    private final IntentStatsRepository repository;

    @Transactional
    public void recordIntent(Long userId, String botId, LocalDate date, String intent) {
        if (userId == null || date == null || intent == null || intent.isBlank()) return;
        String safeBotId = botId != null && !botId.isBlank() ? botId : "";
        String safeIntent = intent.length() > 128 ? intent.substring(0, 128) : intent;
        repository.findByUserIdAndBotIdAndAggregateDateAndIntent(userId, safeBotId, date, safeIntent)
                .ifPresentOrElse(
                        stats -> {
                            stats.setCount(stats.getCount() + 1);
                            repository.save(stats);
                        },
                        () -> repository.save(IntentStats.builder()
                                .userId(userId)
                                .botId(safeBotId)
                                .aggregateDate(date)
                                .intent(safeIntent)
                                .count(1L)
                                .build())
                );
    }

    public List<String> getTopIntents(Long userId, String botId, LocalDate from, LocalDate to, int limit) {
        if (userId == null || botId == null || from == null || to == null) return List.of();
        List<String> all = repository.findTopIntentNamesByUserIdAndBotIdAndDateBetween(userId, botId, from, to);
        return all.size() > limit ? all.subList(0, limit) : all;
    }
}
