package com.tomirapaccioni.botplatform.botcatalog.application.service;

import com.tomirapaccioni.botplatform.botcatalog.domain.Bot;
import com.tomirapaccioni.botplatform.botcatalog.domain.BotConfig;
import com.tomirapaccioni.botplatform.botcatalog.domain.BotType;
import com.tomirapaccioni.botplatform.botcatalog.infrastructure.integration.SubscriptionClient;
import com.tomirapaccioni.botplatform.botcatalog.infrastructure.persistence.BotRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class BotCatalogApplicationService {

    private final BotRepository botRepository;
    private final SubscriptionClient subscriptionClient;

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

    public Optional<BotConfig> getBotConfig(String botId) {
        return getBotById(botId).map(Bot::getConfig);
    }

    public List<Bot> getBotsByUserId(Long userId) {
        try {
            return botRepository.findByUserId(userId);
        } catch (Exception e) {
            log.error("Error getBotsByUserId {}: {}", userId, e.getMessage());
            return List.of();
        }
    }

    public Optional<Bot> getBotByIdAndUserId(String botId, Long userId) {
        try {
            return botRepository.findByIdAndUserId(botId, userId);
        } catch (Exception e) {
            log.debug("Error getBotByIdAndUserId {} {}: {}", botId, userId, e.getMessage());
            return Optional.empty();
        }
    }

    @Transactional
    public Bot createBotForUser(Long userId, String botId, String name, BotType type,
                                String description, Boolean active, BotConfig config) {
        if (botId == null || botId.isBlank()) {
            throw new IllegalArgumentException("El ID del bot es requerido");
        }
        int currentCount = getBotsByUserId(userId).size();
        if (!subscriptionClient.canCreateBot(userId, currentCount)) {
            throw new IllegalStateException(
                    "Has alcanzado el límite de bots de tu plan. Actualizá tu suscripción para crear más bots.");
        }
        if (botRepository.existsById(botId)) {
            throw new IllegalArgumentException("Ya existe un bot con ID: " + botId);
        }
        if (config == null) {
            config = BotConfig.builder().build();
        }
        Bot bot = Bot.builder()
                .id(botId)
                .name(name)
                .type(type)
                .description(description)
                .active(active != null ? active : true)
                .config(config)
                .userId(userId)
                .build();
        return botRepository.save(bot);
    }

    @Transactional
    public Optional<Bot> updateBotForUser(String botId, Long userId, String name, BotType type,
                                           String description, Boolean active, BotConfig config) {
        Optional<Bot> opt = botRepository.findByIdAndUserId(botId, userId);
        if (opt.isEmpty()) return Optional.empty();
        Bot bot = opt.get();
        if (name != null) bot.setName(name);
        if (type != null) bot.setType(type);
        if (description != null) bot.setDescription(description);
        if (active != null) bot.setActive(active);
        if (config != null) bot.setConfig(config);
        return Optional.of(botRepository.save(bot));
    }

    @Transactional
    public boolean deleteBotForUser(String botId, Long userId) {
        if (!botRepository.existsByIdAndUserId(botId, userId)) return false;
        botRepository.deleteById(botId);
        return true;
    }

    @Transactional
    public Optional<Bot> setBotActiveForUser(String botId, Long userId, boolean active) {
        Optional<Bot> opt = botRepository.findByIdAndUserId(botId, userId);
        if (opt.isEmpty()) return Optional.empty();
        Bot bot = opt.get();
        bot.setActive(active);
        return Optional.of(botRepository.save(bot));
    }
}
