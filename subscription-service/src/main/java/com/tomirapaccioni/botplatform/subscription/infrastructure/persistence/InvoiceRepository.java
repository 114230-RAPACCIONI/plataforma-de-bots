package com.tomirapaccioni.botplatform.subscription.infrastructure.persistence;

import com.tomirapaccioni.botplatform.subscription.domain.Invoice;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {

    List<Invoice> findByUserIdOrderByPeriodStartDesc(Long userId);

    Optional<Invoice> findByIdAndUserId(Long id, Long userId);

    Optional<Invoice> findByUserIdAndPeriodStart(Long userId, LocalDate periodStart);
}
