package com.tomirapaccioni.botplatform.audit.application.service;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

/**
 * Servicio de utilidad para conversión de rangos de fechas.
 * Centraliza la lógica de LocalDate → Instant para consultas de auditoría.
 */
@Component
public class DateRangeService {

    /**
     * Convierte una fecha local (inclusive) al inicio del día en UTC.
     */
    public Instant toStartOfDayUtc(LocalDate date) {
        return date != null ? date.atStartOfDay(ZoneOffset.UTC).toInstant() : null;
    }

    /**
     * Convierte una fecha local (inclusive) al final del día en UTC (inicio del día siguiente).
     */
    public Instant toEndOfDayUtc(LocalDate date) {
        return date != null ? date.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant() : null;
    }
}
