package com.tomirapaccioni.botplatform.subscription.application.port;

import com.tomirapaccioni.botplatform.subscription.domain.Invoice;

/**
 * Puerto para generación de PDF de facturas (implementado en infraestructura).
 */
public interface InvoicePdfPort {

    /**
     * Genera el PDF de la factura.
     *
     * @param invoice factura con datos a incluir
     * @return bytes del PDF
     */
    byte[] generatePdf(Invoice invoice);
}
