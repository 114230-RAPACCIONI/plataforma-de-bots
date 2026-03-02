package com.tomirapaccioni.botplatform.subscription.application.service;

import com.tomirapaccioni.botplatform.subscription.application.port.InvoicePdfPort;
import com.tomirapaccioni.botplatform.subscription.domain.Invoice;
import com.tomirapaccioni.botplatform.subscription.domain.InvoiceStatus;
import com.tomirapaccioni.botplatform.subscription.domain.SubscriptionPlan;
import com.tomirapaccioni.botplatform.subscription.infrastructure.persistence.InvoiceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InvoiceServiceTest {

    @Mock
    private InvoiceRepository invoiceRepository;

    @Mock
    private InvoicePdfPort invoicePdfPort;

    @InjectMocks
    private InvoiceService invoiceService;

    private static final Long USER_ID = 1L;

    @BeforeEach
    void setUp() {
        // Reset mocks if needed
    }

    @Test
    void findByUserId_whenNull_returnsEmptyList() {
        List<Invoice> result = invoiceService.findByUserId(null);
        assertThat(result).isEmpty();
    }

    @Test
    void findByUserId_whenValid_returnsFromRepository() {
        List<Invoice> expected = List.of();
        when(invoiceRepository.findByUserIdOrderByPeriodStartDesc(USER_ID)).thenReturn(expected);
        List<Invoice> result = invoiceService.findByUserId(USER_ID);
        assertThat(result).isEmpty();
        verify(invoiceRepository).findByUserIdOrderByPeriodStartDesc(USER_ID);
    }

    @Test
    void findByIdAndUserId_whenNullId_returnsEmpty() {
        assertThat(invoiceService.findByIdAndUserId(null, USER_ID)).isEmpty();
    }

    @Test
    void findByIdAndUserId_whenNullUserId_returnsEmpty() {
        assertThat(invoiceService.findByIdAndUserId(1L, null)).isEmpty();
    }

    @Test
    void findByIdAndUserId_givenInvoiceExistsForUser_whenFind_thenReturnsInvoice() {
        // Given
        Invoice invoice = Invoice.builder()
                .id(42L)
                .userId(USER_ID)
                .periodStart(LocalDate.of(2025, 1, 1))
                .amount(java.math.BigDecimal.TEN)
                .status(InvoiceStatus.PAID)
                .build();
        when(invoiceRepository.findByIdAndUserId(42L, USER_ID)).thenReturn(Optional.of(invoice));

        // When
        Optional<Invoice> result = invoiceService.findByIdAndUserId(42L, USER_ID);

        // Then
        assertThat(result).isPresent();
        assertThat(result.get().getId()).isEqualTo(42L);
        assertThat(result.get().getUserId()).isEqualTo(USER_ID);
        verify(invoiceRepository).findByIdAndUserId(42L, USER_ID);
    }

    // ---------- create ----------
    @Test
    void create_givenInvoiceWithoutCreatedAt_whenCreate_thenSetsCreatedAtAndSaves() {
        // Given
        Invoice invoice = Invoice.builder()
                .userId(USER_ID)
                .periodStart(LocalDate.of(2025, 1, 1))
                .amount(java.math.BigDecimal.TEN)
                .status(InvoiceStatus.PENDING)
                .build();
        Invoice saved = Invoice.builder()
                .id(1L)
                .userId(USER_ID)
                .periodStart(invoice.getPeriodStart())
                .amount(invoice.getAmount())
                .status(InvoiceStatus.PENDING)
                .createdAt(LocalDateTime.now())
                .build();
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(i -> {
            Invoice inv = i.getArgument(0);
            return inv.getCreatedAt() != null ? inv : saved;
        });

        // When
        Invoice result = invoiceService.create(invoice);

        // Then
        assertThat(result).isNotNull();
        verify(invoiceRepository).save(any(Invoice.class));
    }

    @Test
    void create_givenInvoiceWithCreatedAt_whenCreate_thenPreservesCreatedAtAndSaves() {
        // Given
        LocalDateTime fixed = LocalDateTime.of(2025, 1, 15, 10, 0);
        Invoice invoice = Invoice.builder()
                .userId(USER_ID)
                .periodStart(LocalDate.of(2025, 1, 1))
                .amount(java.math.BigDecimal.TEN)
                .status(InvoiceStatus.PAID)
                .createdAt(fixed)
                .build();
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(i -> i.getArgument(0));

        // When
        Invoice result = invoiceService.create(invoice);

        // Then
        assertThat(result.getCreatedAt()).isEqualTo(fixed);
        verify(invoiceRepository).save(invoice);
    }

    // ---------- getPdfBytes ----------
    @Test
    void getPdfBytes_givenNullInvoiceId_returnsEmpty() {
        // When
        Optional<byte[]> result = invoiceService.getPdfBytes(null, USER_ID);
        // Then
        assertThat(result).isEmpty();
        verify(invoiceRepository, never()).findByIdAndUserId(any(), any());
    }

    @Test
    void getPdfBytes_givenNullUserId_returnsEmpty() {
        // When
        Optional<byte[]> result = invoiceService.getPdfBytes(1L, null);
        // Then
        assertThat(result).isEmpty();
    }

    @Test
    void getPdfBytes_givenInvoiceNotFound_returnsEmpty() {
        // Given
        when(invoiceRepository.findByIdAndUserId(1L, USER_ID)).thenReturn(Optional.empty());

        // When
        Optional<byte[]> result = invoiceService.getPdfBytes(1L, USER_ID);

        // Then
        assertThat(result).isEmpty();
        verify(invoiceRepository).findByIdAndUserId(1L, USER_ID);
        verify(invoicePdfPort, never()).generatePdf(any());
    }

    @Test
    void getPdfBytes_givenInvoiceFound_whenGetPdf_thenReturnsPdfBytesFromPort() {
        // Given
        Invoice invoice = Invoice.builder()
                .id(1L)
                .userId(USER_ID)
                .periodStart(LocalDate.of(2025, 1, 1))
                .amount(java.math.BigDecimal.TEN)
                .status(InvoiceStatus.PAID)
                .build();
        when(invoiceRepository.findByIdAndUserId(1L, USER_ID)).thenReturn(Optional.of(invoice));
        byte[] pdfBytes = new byte[]{'%', 'P', 'D', 'F'};
        when(invoicePdfPort.generatePdf(invoice)).thenReturn(pdfBytes);

        // When
        Optional<byte[]> result = invoiceService.getPdfBytes(1L, USER_ID);

        // Then
        assertThat(result).isPresent();
        assertThat(result.get()).isEqualTo(pdfBytes);
        verify(invoicePdfPort).generatePdf(invoice);
    }

    @Test
    void ensureInvoiceForPayment_whenUserIdNull_returnsNull() {
        Invoice result = invoiceService.ensureInvoiceForPayment(null, SubscriptionPlan.STARTER);
        assertThat(result).isNull();
    }

    @Test
    void ensureInvoiceForPayment_whenPlanNull_returnsNull() {
        Invoice result = invoiceService.ensureInvoiceForPayment(USER_ID, null);
        assertThat(result).isNull();
    }

    @Test
    void ensureInvoiceForPayment_whenExisting_returnsExisting() {
        YearMonth current = YearMonth.now();
        LocalDate periodStart = current.atDay(1);
        Invoice existing = Invoice.builder()
                .id(1L)
                .userId(USER_ID)
                .periodStart(periodStart)
                .amount(SubscriptionPlan.STARTER.getPrice())
                .status(InvoiceStatus.PAID)
                .build();
        when(invoiceRepository.findByUserIdAndPeriodStart(USER_ID, periodStart)).thenReturn(Optional.of(existing));

        Invoice result = invoiceService.ensureInvoiceForPayment(USER_ID, SubscriptionPlan.STARTER);

        assertThat(result).isEqualTo(existing);
        assertThat(result.getId()).isEqualTo(1L);
    }

    @Test
    void ensureInvoiceForPayment_whenNotExisting_createsAndReturns() {
        YearMonth current = YearMonth.now();
        LocalDate periodStart = current.atDay(1);
        when(invoiceRepository.findByUserIdAndPeriodStart(USER_ID, periodStart)).thenReturn(Optional.empty());
        Invoice saved = Invoice.builder()
                .id(1L)
                .userId(USER_ID)
                .periodStart(periodStart)
                .periodEnd(current.atEndOfMonth())
                .amount(SubscriptionPlan.STARTER.getPrice())
                .currency("ARS")
                .status(InvoiceStatus.PAID)
                .build();
        when(invoiceRepository.save(any(Invoice.class))).thenReturn(saved);

        Invoice result = invoiceService.ensureInvoiceForPayment(USER_ID, SubscriptionPlan.STARTER);

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo(1L);
        verify(invoiceRepository).save(any(Invoice.class));
    }
}
