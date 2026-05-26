package com.tomirapaccioni.botplatform.audit.application.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(MockitoExtension.class)
@DisplayName("DateRangeService")
class DateRangeServiceTest {

    @InjectMocks
    private DateRangeService dateRangeService;

    @Test
    @DisplayName("toStartOfDayUtc - fecha válida -> inicio del día")
    void toStartOfDayUtc_validDate_returnsStartOfDay() {
        // Given
        LocalDate date = LocalDate.of(2026, 3, 2);

        // When
        Instant result = dateRangeService.toStartOfDayUtc(date);

        // Then
        assertThat(result).isNotNull();
        assertThat(result).isEqualTo(LocalDate.of(2026, 3, 2).atStartOfDay(ZoneOffset.UTC).toInstant());
    }

    @Test
    @DisplayName("toStartOfDayUtc - null -> null")
    void toStartOfDayUtc_null_returnsNull() {
        // When
        Instant result = dateRangeService.toStartOfDayUtc(null);

        // Then
        assertThat(result).isNull();
    }

    @Test
    @DisplayName("toEndOfDayUtc - fecha válida -> inicio del día siguiente")
    void toEndOfDayUtc_validDate_returnsNextDayStart() {
        // Given
        LocalDate date = LocalDate.of(2026, 3, 2);

        // When
        Instant result = dateRangeService.toEndOfDayUtc(date);

        // Then
        assertThat(result).isNotNull();
        assertThat(result).isEqualTo(LocalDate.of(2026, 3, 3).atStartOfDay(ZoneOffset.UTC).toInstant());
    }

    @Test
    @DisplayName("toEndOfDayUtc - null -> null")
    void toEndOfDayUtc_null_returnsNull() {
        // When
        Instant result = dateRangeService.toEndOfDayUtc(null);

        // Then
        assertThat(result).isNull();
    }
}
