package com.tomirapaccioni.botplatform.payment.infrastructure.mercadopago;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tomirapaccioni.botplatform.payment.application.dto.TransactionDTO;
import com.tomirapaccioni.botplatform.payment.config.MercadoPagoProperties;
import com.tomirapaccioni.botplatform.payment.domain.SubscriptionPlan;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;

/**
 * Cliente HTTP para la API de Mercado Pago (preapproval y payments).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MercadoPagoClient {

    private static final String MP_PREAPPROVAL_URL = "https://api.mercadopago.com/preapproval";
    private static final String MP_PREAPPROVAL_GET = "https://api.mercadopago.com/preapproval/%s";
    private static final String MP_PAYMENT_GET = "https://api.mercadopago.com/v1/payments/%s";

    private final MercadoPagoProperties properties;
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    @Value("${app.frontend.base-url:http://localhost:4200}")
    private String frontendBaseUrl;

    public boolean isConfigured() {
        String t = properties.getAccessToken();
        return t != null && !t.isBlank() && !"YOUR_ACCESS_TOKEN_HERE".equals(t.trim());
    }

    public String createPreapproval(Long userId, SubscriptionPlan plan, String email, String backUrl) {
        if (!isConfigured()) {
            throw new IllegalStateException("Mercado Pago no configurado. Configure mercadopago.access-token.");
        }
        if (plan == SubscriptionPlan.FREE) {
            throw new IllegalArgumentException("El plan FREE no requiere pago");
        }

        String externalRef = "user_" + userId + "_plan_" + plan.name();
        ZonedDateTime startDate = ZonedDateTime.now(ZoneId.of("America/Argentina/Buenos_Aires"));
        String startDateStr = startDate.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);

        Map<String, Object> body = Map.of(
                "reason", "Suscripción " + plan + " - Bot Platform",
                "external_reference", externalRef,
                "payer_email", email,
                "auto_recurring", Map.of(
                        "frequency", 1,
                        "frequency_type", "months",
                        "start_date", startDateStr,
                        "transaction_amount", plan.getPrice().doubleValue(),
                        "currency_id", "ARS"
                ),
                "back_url", (backUrl == null || backUrl.isEmpty()) ? (frontendBaseUrl + "/subscription") : backUrl
        );

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(properties.getAccessToken().trim());

        try {
            String json = objectMapper.writeValueAsString(body);
            ResponseEntity<Map> resp = restTemplate.exchange(
                    MP_PREAPPROVAL_URL,
                    HttpMethod.POST,
                    new HttpEntity<>(json, headers),
                    Map.class
            );
            if (resp.getStatusCode().is2xxSuccessful() && resp.getBody() != null) {
                String initPoint = (String) resp.getBody().get("init_point");
                log.info("Preapproval MP creado para user {} plan {}", userId, plan);
                return initPoint != null ? initPoint : "";
            }
            throw new RuntimeException("MP no retornó init_point");
        } catch (Exception e) {
            log.error("Error creando preapproval MP: {}", e.getMessage(), e);
            throw new RuntimeException("Error al crear suscripción en Mercado Pago: " + e.getMessage(), e);
        }
    }

    public String getPreapprovalExternalReference(String preapprovalId) {
        if (!isConfigured() || preapprovalId == null || preapprovalId.isBlank()) return null;
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setBearerAuth(properties.getAccessToken().trim());
            String url = String.format(MP_PREAPPROVAL_GET, preapprovalId);
            ResponseEntity<Map> resp = restTemplate.exchange(url, HttpMethod.GET, new HttpEntity<>(headers), Map.class);
            if (resp.getStatusCode().is2xxSuccessful() && resp.getBody() != null) {
                Object ref = resp.getBody().get("external_reference");
                return ref != null ? ref.toString() : null;
            }
        } catch (Exception e) {
            log.warn("Error obteniendo preapproval {}: {}", preapprovalId, e.getMessage());
        }
        return null;
    }

    public TransactionDTO getPaymentStatus(String paymentId) {
        if (!isConfigured() || paymentId == null || paymentId.isBlank()) return null;
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setBearerAuth(properties.getAccessToken().trim());
            String url = String.format(MP_PAYMENT_GET, paymentId);
            ResponseEntity<Map> resp = restTemplate.exchange(url, HttpMethod.GET, new HttpEntity<>(headers), Map.class);
            if (!resp.getStatusCode().is2xxSuccessful() || resp.getBody() == null) return null;
            Map<String, Object> pay = resp.getBody();
            String status = mapStatus((String) pay.get("status"));
            Double amount = pay.get("transaction_amount") != null ? ((Number) pay.get("transaction_amount")).doubleValue() : null;
            String currency = (String) pay.get("currency_id");
            return TransactionDTO.builder()
                    .transactionId(paymentId)
                    .status(status)
                    .amount(amount)
                    .currency(currency)
                    .description((String) pay.get("description"))
                    .build();
        } catch (Exception e) {
            log.warn("Error obteniendo pago {}: {}", paymentId, e.getMessage());
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> getPaymentMetadata(String paymentId) {
        if (!isConfigured() || paymentId == null || paymentId.isBlank()) return null;
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setBearerAuth(properties.getAccessToken().trim());
            String url = String.format(MP_PAYMENT_GET, paymentId);
            ResponseEntity<Map> resp = restTemplate.exchange(url, HttpMethod.GET, new HttpEntity<>(headers), Map.class);
            if (resp.getStatusCode().is2xxSuccessful() && resp.getBody() != null) {
                return (Map<String, Object>) resp.getBody().get("metadata");
            }
        } catch (Exception e) {
            log.warn("Error obteniendo metadata pago {}: {}", paymentId, e.getMessage());
        }
        return null;
    }

    private static String mapStatus(String mpStatus) {
        if (mpStatus == null) return "PENDING";
        return switch (mpStatus.toUpperCase()) {
            case "APPROVED" -> "COMPLETED";
            case "PENDING", "IN_PROCESS" -> "PENDING";
            case "REJECTED" -> "FAILED";
            case "CANCELLED" -> "CANCELLED";
            case "REFUNDED" -> "REFUNDED";
            default -> "PENDING";
        };
    }
}
