package com.tomirapaccioni.botplatform.subscription.infrastructure.pdf;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Font;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfWriter;
import com.tomirapaccioni.botplatform.subscription.domain.Invoice;
import com.tomirapaccioni.botplatform.subscription.domain.InvoiceStatus;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.format.DateTimeFormatter;

/**
 * Genera un PDF simple con los datos de la factura.
 */
public final class InvoicePdfGenerator {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private InvoicePdfGenerator() {}

    public static byte[] generate(Invoice invoice) throws DocumentException, IOException {
        Document document = new Document();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PdfWriter.getInstance(document, out);
        document.open();

        Font titleFont = new Font(Font.HELVETICA, 18, Font.BOLD);
        Font normalFont = new Font(Font.HELVETICA, 12);

        document.add(new Paragraph("Factura", titleFont));
        document.add(new Paragraph(" "));
        document.add(new Paragraph("Número: " + invoice.getId(), normalFont));
        document.add(new Paragraph("Estado: " + statusLabel(invoice.getStatus()), normalFont));
        document.add(new Paragraph("Período: " + invoice.getPeriodStart().format(DATE_FMT) + " - " + invoice.getPeriodEnd().format(DATE_FMT), normalFont));
        document.add(new Paragraph("Fecha emisión: " + (invoice.getCreatedAt() != null ? invoice.getCreatedAt().toLocalDate().format(DATE_FMT) : "-"), normalFont));
        document.add(new Paragraph("Monto: " + invoice.getCurrency() + " " + invoice.getAmount(), normalFont));
        document.add(new Paragraph(" "));
        document.add(new Paragraph("Bot Platform - Suscripción", normalFont));

        document.close();
        return out.toByteArray();
    }

    private static String statusLabel(InvoiceStatus status) {
        if (status == null) return "-";
        return switch (status) {
            case PAID -> "Pagada";
            case PENDING -> "Pendiente";
            case FAILED -> "Fallida";
        };
    }
}
