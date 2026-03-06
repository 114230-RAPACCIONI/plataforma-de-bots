package com.tomirapaccioni.botplatform.analytics.application.service;

import com.tomirapaccioni.botplatform.analytics.domain.UsageAggregate;
import com.tomirapaccioni.botplatform.analytics.infrastructure.persistence.UsageAggregateRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;

/**
 * Servicio para registrar y consultar agregados de uso (mensajes por usuario/día, opcionalmente por bot).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UsageAggregateService {

    private final UsageAggregateRepository repository;
    private final IntentStatsService intentStatsService;

    /**
     * Incrementa en 1 el contador de mensajes para (userId, botId, hoy). Crea la fila si no existe.
     * Opcionalmente registra latencyMs para métricas de latencia.
     */
    @Transactional
    public void recordMessage(Long userId, String botId, LocalDate date) {
        recordMessage(userId, botId, date, null, null);
    }

    /**
     * Registra un mensaje con latencia e intent opcionales.
     */
    @Transactional
    public void recordMessage(Long userId, String botId, LocalDate date, Long latencyMs, String intent) {
        if (userId == null || date == null) return;
        String safeBotId = botId != null && !botId.isBlank() ? botId : "";
        long latency = latencyMs != null && latencyMs > 0 ? latencyMs : 0;
        repository.findByUserIdAndBotIdAndAggregateDate(userId, safeBotId, date)
            .ifPresentOrElse(
                agg -> {
                    agg.setMessageCount(agg.getMessageCount() + 1);
                    agg.setTotalLatencyMs((agg.getTotalLatencyMs() != null ? agg.getTotalLatencyMs() : 0) + latency);
                    repository.save(agg);
                },
                () -> repository.save(UsageAggregate.builder()
                    .userId(userId)
                    .botId(safeBotId)
                    .aggregateDate(date)
                    .messageCount(1L)
                    .totalLatencyMs(latency)
                    .build())
            );
        if (intent != null && !intent.isBlank()) {
            intentStatsService.recordIntent(userId, safeBotId, date, intent);
        }
    }

    /**
     * Total de mensajes de un usuario en el mes indicado (suma de todos los días y bots).
     */
    public long getMessageCountForMonth(Long userId, YearMonth month) {
        if (userId == null || month == null) return 0;
        LocalDate start = month.atDay(1);
        LocalDate end = month.atEndOfMonth();
        return repository.sumMessageCountByUserIdAndDateBetween(userId, start, end);
    }

    /**
     * Total de mensajes de un usuario para un bot en el rango de fechas.
     */
    public long getMessageCountForBotAndMonth(Long userId, String botId, LocalDate from, LocalDate to) {
        if (userId == null || from == null || to == null) return 0;
        String safeBotId = botId != null && !botId.isBlank() ? botId : "";
        return repository.sumMessageCountByUserIdAndBotIdAndDateBetween(userId, safeBotId, from, to);
    }

    /**
     * Suma de latencia total para un usuario y bot en el rango de fechas.
     */
    public long getTotalLatencyMsForBotAndMonth(Long userId, String botId, LocalDate from, LocalDate to) {
        if (userId == null || from == null || to == null) return 0;
        String safeBotId = botId != null && !botId.isBlank() ? botId : "";
        return repository.sumTotalLatencyMsByUserIdAndBotIdAndDateBetween(userId, safeBotId, from, to);
    }
}
