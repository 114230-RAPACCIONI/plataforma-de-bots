package com.tomirapaccioni.botplatform.logging;

/**
 * Constantes para logging y observabilidad distribuida.
 * Usar estas claves en MDC y en cabeceras HTTP para mantener consistencia.
 */
public final class LoggingConstants {

    /** Cabecera HTTP para correlation-id (propagación entre servicios). */
    public static final String HEADER_CORRELATION_ID = "X-Correlation-Id";
    /** Cabecera HTTP para trace-id (compatible con OpenTelemetry/W3C Trace Context). */
    public static final String HEADER_TRACE_ID = "X-Trace-Id";
    /** Cabecera HTTP para userId (inyectada por gateway cuando hay X-API-Key). */
    public static final String HEADER_USER_ID = "X-User-Id";
    /** Cabecera HTTP para botId (inyectada por gateway cuando hay X-API-Key). */
    public static final String HEADER_BOT_ID = "X-Bot-Id";

    /** Clave MDC para correlation-id (aparece en cada línea de log). */
    public static final String MDC_CORRELATION_ID = "correlationId";
    /** Clave MDC para trace-id. */
    public static final String MDC_TRACE_ID = "traceId";
    /** Clave MDC opcional: userId (cuando está disponible tras autenticación). */
    public static final String MDC_USER_ID = "userId";
    /** Clave MDC opcional: botId (en bot-runtime, api-key context). */
    public static final String MDC_BOT_ID = "botId";

    private LoggingConstants() {}
}
