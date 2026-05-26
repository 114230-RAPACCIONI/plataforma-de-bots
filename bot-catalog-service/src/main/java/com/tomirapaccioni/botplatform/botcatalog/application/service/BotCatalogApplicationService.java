package com.tomirapaccioni.botplatform.botcatalog.application.service;

import com.tomirapaccioni.botplatform.botcatalog.domain.Bot;
import com.tomirapaccioni.botplatform.botcatalog.domain.BotConfig;
import com.tomirapaccioni.botplatform.botcatalog.domain.BotType;
import com.tomirapaccioni.botplatform.botcatalog.domain.BotVersion;
import com.tomirapaccioni.botplatform.botcatalog.domain.BotVersionStatus;
import com.tomirapaccioni.botplatform.botcatalog.application.port.PlatformEventPublisher;
import com.tomirapaccioni.botplatform.botcatalog.infrastructure.integration.AuditClient;
import com.tomirapaccioni.botplatform.botcatalog.infrastructure.integration.OrganizationClient;
import com.tomirapaccioni.botplatform.botcatalog.infrastructure.integration.SubscriptionClient;
import com.tomirapaccioni.botplatform.botcatalog.infrastructure.integration.WebhookClient;
import com.tomirapaccioni.botplatform.botcatalog.infrastructure.persistence.BotRepository;
import com.tomirapaccioni.botplatform.botcatalog.infrastructure.persistence.BotVersionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.tomirapaccioni.botplatform.events.EventPayloadKeys;
import com.tomirapaccioni.botplatform.events.EventType;
import org.springframework.beans.factory.annotation.Value;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class BotCatalogApplicationService {

    private final BotRepository botRepository;
    private final BotVersionRepository botVersionRepository;
    private final SubscriptionClient subscriptionClient;
    private final AuditClient auditClient;
    private final OrganizationClient organizationClient;
    private final WebhookClient webhookClient;
    private final PermissionService permissionService;
    private final PlatformEventPublisher platformEventPublisher;

    @Value("${app.events.rabbitmq.enabled:false}")
    private boolean eventsRabbitmqEnabled;

    public Optional<Bot> getBotById(String botId) {
        try {
            return botRepository.findById(botId);
        } catch (Exception e) {
            log.debug("Error getBotById {}: {}", botId, e.getMessage());
            return Optional.empty();
        }
    }

    public boolean isBotActive(String botId) {
        return getBotById(botId).map(Bot::getActive).orElse(false);
    }

    /** Config para el runtime: usa la versión publicada si existe, sino el config actual del bot (draft). */
    public Optional<BotConfig> getBotConfig(String botId) {
        Optional<Bot> botOpt = getBotById(botId);
        if (botOpt.isEmpty()) return Optional.empty();
        Bot bot = botOpt.get();
        if (bot.getPublishedVersionId() != null) {
            return botVersionRepository.findByIdAndBotId(bot.getPublishedVersionId(), botId)
                    .map(BotVersion::toBotConfig);
        }
        return Optional.ofNullable(bot.getConfig()).or(() -> Optional.of(BotConfig.builder().build()));
    }

    /** Lista bots: si organizationId es null, solo personales (user_id = userId, organization_id null). Si organizationId no null, bots de la org (requiere VIEWER+). */
    public List<Bot> getBotsByUserId(Long userId, Long organizationId) {
        try {
            if (organizationId == null) {
                return botRepository.findByUserIdAndOrganizationIdIsNull(userId);
            }
            if (!organizationClient.isConfigured() || !organizationClient.hasRoleAtLeast(organizationId, userId, "VIEWER")) {
                return List.of();
            }
            return botRepository.findByOrganizationId(organizationId);
        } catch (Exception e) {
            log.error("Error getBotsByUserId {} org{}: {}", userId, organizationId, e.getMessage());
            return List.of();
        }
    }

    /** Compatibilidad: lista solo bots personales. */
    public List<Bot> getBotsByUserId(Long userId) {
        return getBotsByUserId(userId, null);
    }

    /** Acceso si es dueño personal (userId + org null) o tiene VIEWER+ en la org del bot. */
    public Optional<Bot> getBotByIdAndUserId(String botId, Long userId) {
        try {
            Optional<Bot> opt = botRepository.findById(botId);
            if (opt.isEmpty()) return Optional.empty();
            Bot bot = opt.get();
            if (bot.getOrganizationId() == null) {
                return userId != null && userId.equals(bot.getUserId()) ? opt : Optional.empty();
            }
            return organizationClient.isConfigured() && organizationClient.hasRoleAtLeast(bot.getOrganizationId(), userId, "VIEWER") ? opt : Optional.empty();
        } catch (Exception e) {
            log.debug("Error getBotByIdAndUserId {} {}: {}", botId, userId, e.getMessage());
            return Optional.empty();
        }
    }

    /** Lanza SecurityException si el usuario puede ver el bot pero no editarlo (403). */
    private void requireEditPermission(String botId, Long userId) {
        if (permissionService.canViewBot(userId, botId) && !permissionService.canEditBot(userId, botId)) {
            throw new SecurityException("No tienes permiso para realizar esta acción en este bot");
        }
    }

    @Transactional(isolation = Isolation.SERIALIZABLE)
    public Bot createBotForUser(Long userId, String botId, String name, BotType type,
                                String description, Boolean active, BotConfig config, Long organizationId) {
        validateCreateBotRequest(userId, botId, organizationId);
        if (config == null) {
            config = BotConfig.builder().build();
        }
        Bot bot = buildBotEntity(botId, name, type, description, active, config, userId, organizationId);
        Bot saved = botRepository.save(bot);
        auditClient.record(userId, "create_bot", "bot", botId, name);
        return saved;
    }

    void validateCreateBotRequest(Long userId, String botId, Long organizationId) {
        if (botId == null || botId.isBlank()) {
            throw new IllegalArgumentException("El ID del bot es requerido");
        }
        if (organizationId != null && (!organizationClient.isConfigured() || !organizationClient.hasRoleAtLeast(organizationId, userId, "MEMBER"))) {
            throw new SecurityException("No tienes permiso para crear bots en esta organización");
        }
        int currentCount = Math.toIntExact(botRepository.countByUserId(userId));
        if (!subscriptionClient.canCreateBot(userId, currentCount)) {
            throw new IllegalStateException(
                    "Has alcanzado el límite de bots de tu plan. Actualizá tu suscripción para crear más bots.");
        }
        if (botRepository.existsById(botId)) {
            throw new IllegalArgumentException("Ya existe un bot con ID: " + botId);
        }
    }

    Bot buildBotEntity(String botId, String name, BotType type, String description, Boolean active,
                      BotConfig config, Long userId, Long organizationId) {
        return Bot.builder()
                .id(botId)
                .name(name)
                .type(type)
                .description(description)
                .active(active != null ? active : true)
                .config(config)
                .userId(userId)
                .organizationId(organizationId)
                .build();
    }

    @Transactional
    public Optional<Bot> updateBotForUser(String botId, Long userId, String name, BotType type,
                                           String description, Boolean active, BotConfig config) {
        Optional<Bot> opt = getBotByIdAndUserId(botId, userId);
        if (opt.isEmpty()) return Optional.empty();
        requireEditPermission(botId, userId);
        Bot bot = opt.get();
        if (name != null) bot.setName(name);
        if (type != null) bot.setType(type);
        if (description != null) bot.setDescription(description);
        if (active != null) bot.setActive(active);
        if (config != null) bot.setConfig(config);
        Bot saved = botRepository.save(bot);
        auditClient.record(userId, "update_bot", "bot", botId, name);
        return Optional.of(saved);
    }

    @Transactional
    public boolean deleteBotForUser(String botId, Long userId) {
        Optional<Bot> opt = getBotByIdAndUserId(botId, userId);
        if (opt.isEmpty()) return false;
        requireEditPermission(botId, userId);
        auditClient.record(userId, "delete_bot", "bot", botId, null);
        botRepository.deleteById(botId);
        return true;
    }

    @Transactional
    public Optional<Bot> setBotActiveForUser(String botId, Long userId, boolean active) {
        Optional<Bot> opt = getBotByIdAndUserId(botId, userId);
        if (opt.isEmpty()) return Optional.empty();
        requireEditPermission(botId, userId);
        Bot bot = opt.get();
        bot.setActive(active);
        return Optional.of(botRepository.save(bot));
    }

    /** Publicar: crea una versión PUBLISHED con el config actual del bot y la marca como publicada. */
    @Transactional
    public Optional<BotVersion> publish(String botId, Long userId) {
        Optional<Bot> opt = getBotByIdAndUserId(botId, userId);
        if (opt.isEmpty()) return Optional.empty();
        requireEditPermission(botId, userId);
        Bot bot = opt.get();
        BotConfig config = bot.getConfig() != null ? bot.getConfig() : BotConfig.builder().build();
        int nextVersion = computeNextVersionNumber(botId);
        BotVersion version = BotVersion.fromConfig(botId, nextVersion, BotVersionStatus.PUBLISHED, config);
        version = botVersionRepository.save(version);
        bot.setPublishedVersionId(version.getId());
        botRepository.save(bot);
        log.info("Bot published: botId={} version={}", botId, version.getVersionNumber());
        Map<String, Object> payload = new HashMap<>();
        payload.put(EventPayloadKeys.BOT_ID, botId);
        payload.put(EventPayloadKeys.VERSION_ID, version.getId());
        payload.put("versionNumber", version.getVersionNumber());
        if (!eventsRabbitmqEnabled) {
            webhookClient.dispatch(userId, "bot_published", payload);
        }
        platformEventPublisher.publish(EventType.BOT_PUBLISHED, userId, payload);
        return Optional.of(version);
    }

    /** Lista versiones del bot (para rollback/ver historial). */
    public List<BotVersion> listVersions(String botId, Long userId) {
        if (getBotByIdAndUserId(botId, userId).isEmpty()) return List.of();
        return botVersionRepository.findByBotIdOrderByVersionNumberDesc(botId);
    }

    /** Rollback: usar una versión anterior como publicada. */
    @Transactional
    public boolean setPublishedVersion(String botId, Long versionId, Long userId) {
        Optional<Bot> botOpt = getBotByIdAndUserId(botId, userId);
        if (botOpt.isEmpty()) return false;
        requireEditPermission(botId, userId);
        Optional<BotVersion> versionOpt = botVersionRepository.findByIdAndBotId(versionId, botId);
        if (versionOpt.isEmpty()) return false;
        Bot bot = botOpt.get();
        bot.setPublishedVersionId(versionId);
        botRepository.save(bot);
        log.info("Bot published version set: botId={} versionId={}", botId, versionId);
        webhookClient.dispatch(userId, "bot_version_rollback", Map.of("botId", botId, "versionId", versionId));
        return true;
    }

    int computeNextVersionNumber(String botId) {
        return botVersionRepository.findByBotIdOrderByVersionNumberDesc(botId).stream()
                .mapToInt(BotVersion::getVersionNumber)
                .max()
                .orElse(0) + 1;
    }
}
