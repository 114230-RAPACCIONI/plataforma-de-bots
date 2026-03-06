package com.tomirapaccioni.botplatform.audit.application.service;

import com.tomirapaccioni.botplatform.audit.domain.AuditEvent;
import com.tomirapaccioni.botplatform.audit.infrastructure.persistence.AuditEventRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests para el método privado findEventsByUserIdAndDateRange usando ReflectionTestUtils.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("AuditService - métodos privados")
class AuditServicePrivateMethodTest {

    @Mock
    private AuditEventRepository repository;

    @InjectMocks
    private AuditService auditService;

    @Test
    @DisplayName("findEventsByUserIdAndDateRange - con fechas -> usa query con rango")
    void findEventsByUserIdAndDateRange_withDates_usesDateRangeQuery() throws Exception {
        // Given
        Instant from = Instant.parse("2026-01-01T00:00:00Z");
        Instant to = Instant.parse("2026-01-31T23:59:59Z");
        Pageable pageable = PageRequest.of(0, 10);
        Page<AuditEvent> expected = new PageImpl<>(List.of());
        when(repository.findByUserIdAndCreatedAtBetweenOrderByCreatedAtDesc(eq(1L), eq(from), eq(to), eq(pageable)))
                .thenReturn(expected);

        // When
        @SuppressWarnings("unchecked")
        Page<AuditEvent> result = (Page<AuditEvent>) ReflectionTestUtils.invokeMethod(
                auditService, "findEventsByUserIdAndDateRange", 1L, from, to, pageable);

        // Then
        assertThat(result).isNotNull();
        verify(repository).findByUserIdAndCreatedAtBetweenOrderByCreatedAtDesc(eq(1L), eq(from), eq(to), eq(pageable));
    }

    @Test
    @DisplayName("findEventsByUserIdAndDateRange - sin fechas -> usa query simple")
    void findEventsByUserIdAndDateRange_withoutDates_usesSimpleQuery() throws Exception {
        // Given
        Pageable pageable = PageRequest.of(0, 10);
        Page<AuditEvent> expected = new PageImpl<>(List.of());
        when(repository.findByUserIdOrderByCreatedAtDesc(eq(1L), eq(pageable))).thenReturn(expected);

        // When
        @SuppressWarnings("unchecked")
        Page<AuditEvent> result = (Page<AuditEvent>) ReflectionTestUtils.invokeMethod(
                auditService, "findEventsByUserIdAndDateRange", 1L, null, null, pageable);

        // Then
        assertThat(result).isNotNull();
        verify(repository).findByUserIdOrderByCreatedAtDesc(eq(1L), eq(pageable));
    }

    @Test
    @DisplayName("findEventsByUserIdAndDateRange - solo from (sin to) -> usa query simple")
    void findEventsByUserIdAndDateRange_onlyFrom_usesSimpleQuery() throws Exception {
        // Given - cuando solo uno de los dos es null, se usa query simple
        Instant from = Instant.now();
        Pageable pageable = PageRequest.of(0, 10);
        when(repository.findByUserIdOrderByCreatedAtDesc(eq(1L), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of()));

        // When
        ReflectionTestUtils.invokeMethod(
                auditService, "findEventsByUserIdAndDateRange", 1L, from, null, pageable);

        // Then - fromDate != null && toDate != null es false, usa query simple
        verify(repository).findByUserIdOrderByCreatedAtDesc(eq(1L), eq(pageable));
    }
}
