package com.tomirapaccioni.botplatform.subscription.infrastructure.pdf;

import com.tomirapaccioni.botplatform.subscription.application.port.InvoicePdfPort;
import com.tomirapaccioni.botplatform.subscription.domain.Invoice;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * Adaptador que delega la generación de PDF en InvoicePdfGenerator.
 */
@Component
public class InvoicePdfAdapter implements InvoicePdfPort {

    @Override
    public byte[] generatePdf(Invoice invoice) {
        try {
            return InvoicePdfGenerator.generate(invoice);
        } catch (Exception e) {
            throw new RuntimeException("Error generando PDF de factura", e);
        }
    }
}
