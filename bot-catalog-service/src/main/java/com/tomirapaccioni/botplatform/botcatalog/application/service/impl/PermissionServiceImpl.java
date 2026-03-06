package com.tomirapaccioni.botplatform.botcatalog.application.service.impl;

import com.tomirapaccioni.botplatform.botcatalog.application.service.PermissionService;
import com.tomirapaccioni.botplatform.botcatalog.domain.Bot;
import com.tomirapaccioni.botplatform.botcatalog.infrastructure.integration.OrganizationClient;
import com.tomirapaccioni.botplatform.botcatalog.infrastructure.persistence.BotRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class PermissionServiceImpl implements PermissionService {

    private final BotRepository botRepository;
    private final OrganizationClient organizationClient;

    @Override
    public boolean canEditBot(Long userId, String botId) {
        return getBot(botId)
                .map(bot -> canEditBot(bot, userId))
                .orElse(false);
    }

    @Override
    public boolean canViewBot(Long userId, String botId) {
        return getBot(botId)
                .map(bot -> canViewBot(bot, userId))
                .orElse(false);
    }

    private Optional<Bot> getBot(String botId) {
        try {
            return botRepository.findById(botId);
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    private boolean canEditBot(Bot bot, Long userId) {
        if (userId == null) return false;
        if (bot.getOrganizationId() == null) return userId.equals(bot.getUserId());
        return organizationClient.isConfigured()
                && organizationClient.hasRoleAtLeast(bot.getOrganizationId(), userId, "MEMBER");
    }

    private boolean canViewBot(Bot bot, Long userId) {
        if (userId == null) return false;
        if (bot.getOrganizationId() == null) return userId.equals(bot.getUserId());
        return organizationClient.isConfigured()
                && organizationClient.hasRoleAtLeast(bot.getOrganizationId(), userId, "VIEWER");
    }
}
