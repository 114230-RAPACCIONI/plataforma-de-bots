package com.tomirapaccioni.botplatform.runtime.application.util;

import com.tomirapaccioni.botplatform.runtime.application.dto.BotRequestDTO;

/**
 * Genera identificadores de sesión cuando el cliente no proporciona uno.
 */
public final class SessionIdGenerator {

    private SessionIdGenerator() {}

    public static String generate(BotRequestDTO request) {
        return "session-" + request.getBotId() + "-" + request.getUserId() + "-" + System.currentTimeMillis();
    }
}
