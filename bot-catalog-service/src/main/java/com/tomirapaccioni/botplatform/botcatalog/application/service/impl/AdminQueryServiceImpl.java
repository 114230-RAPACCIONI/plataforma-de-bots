package com.tomirapaccioni.botplatform.botcatalog.application.service.impl;

import com.tomirapaccioni.botplatform.botcatalog.application.dto.admin.AdminBotDetailDTO;
import com.tomirapaccioni.botplatform.botcatalog.application.dto.admin.AdminBotSummaryDTO;
import com.tomirapaccioni.botplatform.botcatalog.application.service.AdminQueryService;
import com.tomirapaccioni.botplatform.botcatalog.infrastructure.persistence.BotRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class AdminQueryServiceImpl implements AdminQueryService {

    private final BotRepository botRepository;

    @Override
    @Transactional(readOnly = true)
    public Page<AdminBotSummaryDTO> listBots(Pageable pageable, Long userIdFilter, Long organizationIdFilter, Boolean activeFilter) {
        return botRepository.findAllForAdmin(userIdFilter, organizationIdFilter, activeFilter, pageable)
                .map(AdminBotSummaryDTO::from);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AdminBotDetailDTO> getBotDetail(String botId) {
        return botRepository.findById(botId)
                .map(AdminBotDetailDTO::from);
    }
}
