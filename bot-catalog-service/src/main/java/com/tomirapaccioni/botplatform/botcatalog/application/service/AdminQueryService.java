package com.tomirapaccioni.botplatform.botcatalog.application.service;

import com.tomirapaccioni.botplatform.botcatalog.application.dto.admin.AdminBotDetailDTO;
import com.tomirapaccioni.botplatform.botcatalog.application.dto.admin.AdminBotSummaryDTO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Optional;

/** Consultas de solo lectura para panel super admin. */
public interface AdminQueryService {

    Page<AdminBotSummaryDTO> listBots(Pageable pageable, Long userIdFilter, Long organizationIdFilter, Boolean activeFilter);

    Optional<AdminBotDetailDTO> getBotDetail(String botId);
}
