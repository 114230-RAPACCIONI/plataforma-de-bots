package com.tomirapaccioni.botplatform.botcatalog.application.service.impl;

import com.tomirapaccioni.botplatform.botcatalog.application.service.AdminCommandService;
import com.tomirapaccioni.botplatform.botcatalog.domain.Bot;
import com.tomirapaccioni.botplatform.botcatalog.infrastructure.integration.AuditClient;
import com.tomirapaccioni.botplatform.botcatalog.infrastructure.persistence.BotRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminCommandServiceImpl implements AdminCommandService {

    private final BotRepository botRepository;
    private final AuditClient auditClient;

    @Override
    @Transactional
    public Bot setBotActiveByAdmin(Long adminUserId, String botId, boolean active) {
        Bot bot = botRepository.findById(botId)
                .orElseThrow(() -> new IllegalArgumentException("Bot no encontrado"));
        bot.setActive(active);
        Bot saved = botRepository.save(bot);
        auditClient.record(adminUserId, "admin_bot_active_changed", "bot", botId, "active=" + active);
        return saved;
    }
}
