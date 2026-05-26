package com.tomirapaccioni.botplatform.channel.application.port;

import com.tomirapaccioni.botplatform.channel.application.dto.BotMessageRequest;
import com.tomirapaccioni.botplatform.channel.domain.ChannelConnection;

/**
 * Adaptador unificado por canal. Cada canal (Telegram, WhatsApp, Instagram, etc.)
 * implementa normalización de payload y envío de respuesta.
 */
public interface ChannelAdapter {

    /** Tipo de canal que maneja (telegram, whatsapp, instagram, web_chat). */
    String getChannelType();

    /**
     * Normaliza el payload del webhook al DTO universal.
     *
     * @param payload   JSON crudo del webhook
     * @param connection Conexión (botId, userId)
     * @return BotMessageRequest o null si no es mensaje procesable
     */
    BotMessageRequest normalize(String payload, ChannelConnection connection);

    /**
     * Envía la respuesta del bot al usuario en el canal.
     *
     * @param connection Conexión con credenciales
     * @param sessionId  ID de sesión/chat (chat_id, phone, sender.id, etc.)
     * @param message    Texto a enviar
     * @return true si se envió correctamente
     */
    boolean sendMessage(ChannelConnection connection, String sessionId, String message);
}
