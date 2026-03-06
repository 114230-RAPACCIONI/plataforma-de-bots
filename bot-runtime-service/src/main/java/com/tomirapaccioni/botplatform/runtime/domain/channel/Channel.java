package com.tomirapaccioni.botplatform.runtime.domain.channel;

/**
 * Canal por el que llega un mensaje al bot.
 * Usado en metadata para CRM, analytics y webhooks.
 */
public enum Channel {
    /** Mensaje vía API (X-API-Key). */
    API,
    /** Mensaje desde Telegram. */
    TELEGRAM,
    /** Mensaje desde WhatsApp Cloud API. */
    WHATSAPP,
    /** Mensaje desde Instagram Messaging. */
    INSTAGRAM,
    /** Mensaje desde widget web embebido. */
    WEB_CHAT;

    public String getValue() {
        return name().toLowerCase();
    }
}
