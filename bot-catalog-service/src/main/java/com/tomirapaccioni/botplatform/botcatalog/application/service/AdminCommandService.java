package com.tomirapaccioni.botplatform.botcatalog.application.service;

import com.tomirapaccioni.botplatform.botcatalog.domain.Bot;

/**
 * Acciones de escritura del panel super admin sobre bots.
 */
public interface AdminCommandService {

    Bot setBotActiveByAdmin(Long adminUserId, String botId, boolean active);
}
