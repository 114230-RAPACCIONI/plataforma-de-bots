package com.tomirapaccioni.botplatform.analytics.application.service;

import com.tomirapaccioni.botplatform.analytics.application.dto.AnalyticsUsageDTO;
import com.tomirapaccioni.botplatform.analytics.application.dto.BotAnalyticsDTO;
import com.tomirapaccioni.botplatform.analytics.application.dto.ConversationMessageDTO;
import com.tomirapaccioni.botplatform.analytics.application.dto.ConversationSummaryDTO;
import com.tomirapaccioni.botplatform.analytics.infrastructure.integration.BotCatalogClient;
import com.tomirapaccioni.botplatform.analytics.infrastructure.integration.BotRuntimeClient;
import com.tomirapaccioni.botplatform.analytics.infrastructure.integration.SubscriptionClient;
import com.tomirapaccioni.botplatform.analytics.infrastructure.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

@Service
@Slf4j
@RequiredArgsConstructor
public class AnalyticsApplicationService {

    private final SubscriptionClient subscriptionClient;
    private final BotCatalogClient botCatalogClient;
    private final BotRuntimeClient botRuntimeClient;
    private final UsageAggregateService usageAggregateService;
    private final IntentStatsService intentStatsService;

    public AnalyticsUsageDTO getCurrentUserUsage(String authorizationHeader) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            throw new IllegalStateException("No se encontró usuario autenticado");
        }

        Map<String, Object> usage = subscriptionClient.getUsage(authorizationHeader);
        int messageLimit = getInt(usage, "messageLimit", -1);
        long totalMessagesThisMonth = usageAggregateService.getMessageCountForMonth(userId, YearMonth.now());
        if (totalMessagesThisMonth == 0) {
            totalMessagesThisMonth = getInt(usage, "currentCount", 0);
        }
        double usagePercentage = messageLimit > 0
            ? (100.0 * totalMessagesThisMonth / messageLimit)
            : getDouble(usage, "usagePercentage", 0.0);

        long activeBots = 0;
        if (botCatalogClient.isConfigured()) {
            List<Map<String, Object>> bots = botCatalogClient.getBots(authorizationHeader);
            activeBots = botCatalogClient.countActiveBots(bots);
        }

        return AnalyticsUsageDTO.builder()
                .userId(userId)
                .totalMessagesThisMonth(totalMessagesThisMonth)
                .messageLimit(messageLimit)
                .usagePercentage(usagePercentage)
                .activeBots(activeBots)
                .build();
    }

    public BotAnalyticsDTO getBotAnalytics(String botId, String authorizationHeader) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            throw new IllegalStateException("No se encontró usuario autenticado");
        }
        if (botId == null || botId.isBlank() || botId.length() > 100) {
            throw new IllegalArgumentException("Bot no encontrado o no pertenece al usuario");
        }

        Map<String, Object> bot = botCatalogClient.getBotById(botId, authorizationHeader);
        if (bot == null) {
            throw new IllegalArgumentException("Bot no encontrado o no pertenece al usuario");
        }

        YearMonth month = YearMonth.now();
        LocalDate from = month.atDay(1);
        LocalDate to = month.atEndOfMonth();
        long messagesThisMonth = usageAggregateService.getMessageCountForBotAndMonth(userId, botId, from, to);
        long totalLatencyMs = usageAggregateService.getTotalLatencyMsForBotAndMonth(userId, botId, from, to);
        double avgLatencyMs = messagesThisMonth > 0 && totalLatencyMs > 0
                ? (double) totalLatencyMs / messagesThisMonth
                : 0.0;
        List<String> topIntents = intentStatsService.getTopIntents(userId, botId, from, to, 5);

        return BotAnalyticsDTO.builder()
                .botId(getString(bot, "id", botId))
                .name(getString(bot, "name", ""))
                .type(bot.get("type") != null ? bot.get("type").toString() : "")
                .active(Boolean.TRUE.equals(bot.get("active")))
                .messagesThisMonth(messagesThisMonth)
                .avgLatencyMs(avgLatencyMs > 0 ? Math.round(avgLatencyMs) : null)
                .topIntents(topIntents.isEmpty() ? null : topIntents)
                .build();
    }

    public List<ConversationSummaryDTO> getConversationSummaries(String authorizationHeader) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            throw new IllegalStateException("No se encontró usuario autenticado");
        }
        return botRuntimeClient.getConversations(userId);
    }

    public List<ConversationMessageDTO> getConversationMessages(String sessionId, String authorizationHeader) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            throw new IllegalStateException("No se encontró usuario autenticado");
        }
        if (sessionId == null || sessionId.isBlank()) {
            throw new IllegalArgumentException("sessionId requerido");
        }
        return botRuntimeClient.getConversationMessages(sessionId, userId);
    }

    private static int getInt(Map<String, Object> map, String key, int defaultValue) {
        Object v = map != null ? map.get(key) : null;
        if (v instanceof Number) return ((Number) v).intValue();
        return defaultValue;
    }

    private static double getDouble(Map<String, Object> map, String key, double defaultValue) {
        Object v = map != null ? map.get(key) : null;
        if (v instanceof Number) return ((Number) v).doubleValue();
        return defaultValue;
    }

    private static String getString(Map<String, Object> map, String key, String defaultValue) {
        Object v = map != null ? map.get(key) : null;
        return v != null ? v.toString() : defaultValue;
    }
}
