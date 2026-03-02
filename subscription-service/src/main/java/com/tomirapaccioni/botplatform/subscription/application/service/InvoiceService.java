package com.tomirapaccioni.botplatform.subscription.application.service;

import com.tomirapaccioni.botplatform.subscription.application.port.InvoicePdfPort;
import com.tomirapaccioni.botplatform.subscription.domain.Invoice;
import com.tomirapaccioni.botplatform.subscription.domain.InvoiceStatus;
import com.tomirapaccioni.botplatform.subscription.domain.SubscriptionPlan;
import com.tomirapaccioni.botplatform.subscription.infrastructure.persistence.InvoiceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class InvoiceService {

    private static final String DEFAULT_CURRENCY = "ARS";

    private final InvoiceRepository invoiceRepository;
    private final InvoicePdfPort invoicePdfPort;

    /**
     * Lista facturas del usuario, ordenadas por periodo descendente.
     * Aísla por userId (multi-tenant).
     */
    public List<Invoice> findByUserId(Long userId) {
        if (userId == null) {
            return List.of();
        }
        return invoiceRepository.findByUserIdOrderByPeriodStartDesc(userId);
    }

    /**
     * Obtiene una factura por id solo si pertenece al usuario.
     */
    public Optional<Invoice> findByIdAndUserId(Long id, Long userId) {
        if (id == null || userId == null) {
            return Optional.empty();
        }
        return invoiceRepository.findByIdAndUserId(id, userId);
    }

    /**
     * Crea y persiste una factura (usado desde payment-service vía internal).
     */
    @Transactional
    public Invoice create(Invoice invoice) {
        if (invoice.getCreatedAt() == null) {
            invoice.setCreatedAt(LocalDateTime.now());
        }
        return invoiceRepository.save(invoice);
    }

    /**
     * Crea una factura por el pago del plan para el mes actual, si aún no existe.
     * Idempotente: no duplica factura si ya existe para userId y periodo (evita duplicados en retry del webhook).
     * Maneja condición de carrera: si dos hilos insertan, el segundo captura DataIntegrityViolationException
     * y devuelve la factura existente (constraint UNIQUE user_id + period_start).
     */
    @Transactional
    public Invoice ensureInvoiceForPayment(Long userId, SubscriptionPlan plan) {
        if (userId == null || plan == null) return null;
        YearMonth current = YearMonth.now();
        LocalDate periodStart = current.atDay(1);
        LocalDate periodEnd = current.atEndOfMonth();
        Optional<Invoice> existing = invoiceRepository.findByUserIdAndPeriodStart(userId, periodStart);
        if (existing.isPresent()) {
            log.debug("Factura ya existe para userId={} periodo {}", userId, periodStart);
            return existing.get();
        }
        try {
            Invoice invoice = Invoice.builder()
                    .userId(userId)
                    .periodStart(periodStart)
                    .periodEnd(periodEnd)
                    .amount(plan.getPrice())
                    .currency(DEFAULT_CURRENCY)
                    .status(InvoiceStatus.PAID)
                    .build();
            invoice = invoiceRepository.save(invoice);
            log.info("Factura creada: id={}, userId={}, plan={}, period={}", invoice.getId(), userId, plan, periodStart);
            return invoice;
        } catch (DataIntegrityViolationException e) {
            log.debug("Factura ya creada por otro hilo para userId={} periodo {}: {}", userId, periodStart, e.getMessage());
            return invoiceRepository.findByUserIdAndPeriodStart(userId, periodStart).orElse(null);
        }
    }

    /**
     * Genera el PDF de una factura si existe y pertenece al usuario.
     */
    public Optional<byte[]> getPdfBytes(Long invoiceId, Long userId) {
        if (invoiceId == null || userId == null) return Optional.empty();
        return findByIdAndUserId(invoiceId, userId)
                .map(invoicePdfPort::generatePdf);
    }
}
