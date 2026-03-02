package com.tomirapaccioni.botplatform.subscription.infrastructure.pdf;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import com.tomirapaccioni.botplatform.subscription.domain.Invoice;
import com.tomirapaccioni.botplatform.subscription.domain.InvoiceStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class InvoicePdfGeneratorTest {

    @Test
    void generate_producesNonEmptyPdf() throws Exception {
        Invoice invoice = Invoice.builder()
                .id(1L)
                .userId(1L)
                .periodStart(LocalDate.of(2025, 3, 1))
                .periodEnd(LocalDate.of(2025, 3, 31))
                .amount(new BigDecimal("29.00"))
                .currency("ARS")
                .status(InvoiceStatus.PAID)
                .createdAt(LocalDateTime.now())
                .build();

        byte[] pdf = InvoicePdfGenerator.generate(invoice);

        assertThat(pdf).isNotEmpty();
        assertThat(pdf.length).isGreaterThan(100);
        assertThat(new String(pdf).contains("%PDF")).isTrue();
    }

    @Test
    void generate_includesInvoiceData() throws Exception {
        Invoice invoice = Invoice.builder()
                .id(42L)
                .userId(1L)
                .periodStart(LocalDate.of(2025, 3, 1))
                .periodEnd(LocalDate.of(2025, 3, 31))
                .amount(new BigDecimal("99.00"))
                .currency("ARS")
                .status(InvoiceStatus.PAID)
                .createdAt(LocalDateTime.now())
                .build();

        byte[] pdf = InvoicePdfGenerator.generate(invoice);
        String text = extractTextFromPdf(pdf);

        assertThat(text).contains("42");
        assertThat(text).contains("99");
        assertThat(text).contains("01/03/2025");
        assertThat(text).contains("31/03/2025");
        assertThat(text).contains("Pagada");
    }

    private static String extractTextFromPdf(byte[] pdf) throws Exception {
        PdfReader reader = new PdfReader(pdf);
        try {
            PdfTextExtractor extractor = new PdfTextExtractor(reader);
            return extractor.getTextFromPage(1, false);
        } finally {
            reader.close();
        }
    }
}
