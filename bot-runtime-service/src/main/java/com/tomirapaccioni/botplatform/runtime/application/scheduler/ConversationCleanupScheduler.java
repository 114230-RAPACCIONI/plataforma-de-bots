package com.tomirapaccioni.botplatform.runtime.application.scheduler;

import com.tomirapaccioni.botplatform.events.EventPayloadKeys;
import com.tomirapaccioni.botplatform.events.EventType;
import com.tomirapaccioni.botplatform.runtime.application.port.PlatformEventPublisher;
import com.tomirapaccioni.botplatform.runtime.domain.conversation.ConversationContext;
import com.tomirapaccioni.botplatform.runtime.domain.conversation.Message;
import com.tomirapaccioni.botplatform.runtime.infrastructure.persistence.ConversationContextRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * BLOQUE 8 - cierre automatico de conversaciones inactivas.
 *
 * <p>Por que existe:
 * antes de esta clase, las conversaciones quedaban activas indefinidamente
 * (no se emitia nunca {@link EventType#CONVERSATION_CLOSED}), por lo que:
 * <ul>
 *   <li>crm-service no sabia cuando marcar la conversacion como CERRADA.</li>
 *   <li>analytics-service no podia incrementar contadores de conversaciones finalizadas
 *       ni medir duracion promedio.</li>
 *   <li>automation-service no podia disparar reglas post-conversacion (encuestas,
 *       follow-up, etiquetado).</li>
 *   <li>webhook-service no notificaba al integrador del cliente.</li>
 * </ul>
 *
 * <p>Estrategia: cada N minutos buscamos conversaciones con
 * {@code closedAt IS NULL AND lastActivity < now - inactivityThreshold},
 * las marcamos como cerradas y publicamos {@code conversation.closed}.
 *
 * <p>Compatibilidad: no rompe nada. Conversaciones cerradas siguen siendo
 * legibles por sessionId (el campo {@code closedAt} solo agrega info).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ConversationCleanupScheduler {

    public static final String REASON_INACTIVITY = "INACTIVITY";

    private final ConversationContextRepository contextRepository;
    private final PlatformEventPublisher platformEventPublisher;

    /** Minutos sin actividad para considerar la conversacion cerrada. Default: 30 min. */
    @Value("${app.conversation.inactivity-minutes:30}")
    private int inactivityMinutes;

    /** Limite de conversaciones cerradas por corrida (proteccion contra mega-lotes). */
    @Value("${app.conversation.cleanup.batch-size:200}")
    private int batchSize;

    /**
     * Corre cada N minutos (default 5min). Configurable por
     * {@code app.conversation.cleanup-cron}.
     */
    @Scheduled(cron = "${app.conversation.cleanup-cron:0 */5 * * * *}")
    @Transactional
    public void cleanupInactiveConversations() {
        LocalDateTime cutoff = LocalDateTime.now().minusMinutes(inactivityMinutes);
        List<ConversationContext> inactive = contextRepository.findActiveInactiveBefore(cutoff);

        if (inactive.isEmpty()) {
            log.debug("No hay conversaciones inactivas para cerrar (cutoff={})", cutoff);
            return;
        }

        int closed = 0;
        for (ConversationContext ctx : inactive) {
            if (closed >= batchSize) {
                log.info("Batch size alcanzado ({}); se cerraran las restantes en la proxima corrida", batchSize);
                break;
            }
            closeAndPublish(ctx, REASON_INACTIVITY);
            closed++;
        }
        log.info("ConversationCleanupScheduler: cerradas {} conversaciones inactivas (cutoff={}min)",
            closed, inactivityMinutes);
    }

    /**
     * Marca la conversacion como cerrada y publica {@link EventType#CONVERSATION_CLOSED}.
     * Idempotente: si ya esta cerrada, no hace nada.
     */
    void closeAndPublish(ConversationContext ctx, String reason) {
        if (ctx.getClosedAt() != null) return;
        LocalDateTime now = LocalDateTime.now();
        ctx.setClosedAt(now);
        ctx.setCloseReason(reason);
        contextRepository.save(ctx);

        publishConversationClosed(ctx, reason, now);
    }

    private void publishConversationClosed(ConversationContext ctx, String reason, LocalDateTime closedAt) {
        try {
            Map<String, Object> payload = new HashMap<>();
            payload.put(EventPayloadKeys.BOT_ID, ctx.getBotId());
            payload.put(EventPayloadKeys.SESSION_ID, ctx.getSessionId());
            payload.put(EventPayloadKeys.CONVERSATION_CONTEXT_ID,
                ctx.getId() != null ? String.valueOf(ctx.getId()) : "");
            payload.put("closeReason", reason);
            payload.put("closedAt", closedAt.toString());
            payload.put("startedAt", ctx.getStartTime() != null ? ctx.getStartTime().toString() : null);
            payload.put("lastActivity", ctx.getLastActivity() != null ? ctx.getLastActivity().toString() : null);
            if (ctx.getStartTime() != null) {
                long durationSec = Duration.between(ctx.getStartTime(), closedAt).get(ChronoUnit.SECONDS);
                payload.put("durationSeconds", durationSec);
            }
            int messageCount = ctx.getMessages() != null ? ctx.getMessages().size() : 0;
            payload.put("messageCount", messageCount);

            Long userId = extractPlatformUserId(ctx);
            platformEventPublisher.publish(EventType.CONVERSATION_CLOSED, userId, payload);
        } catch (Exception e) {
            log.warn("Fallo publicando conversation.closed para sessionId={}: {}",
                ctx.getSessionId(), e.getMessage());
        }
    }

    /**
     * userId en {@link ConversationContext} esta como String (puede ser un id externo).
     * Para el evento de plataforma necesitamos el Long del propietario del bot.
     * Devolvemos null si no se puede parsear; el publisher acepta null como "platform-wide".
     */
    private Long extractPlatformUserId(ConversationContext ctx) {
        if (ctx.getUserId() == null) return null;
        try {
            return Long.parseLong(ctx.getUserId());
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
