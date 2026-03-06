package com.tomirapaccioni.botplatform.payment.infrastructure.mercadopago;

import com.tomirapaccioni.botplatform.payment.config.MercadoPagoProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

@Slf4j
@Component
@RequiredArgsConstructor
public class MercadoPagoWebhookValidator {

    private static final String HMAC_SHA256 = "HmacSHA256";
    private final MercadoPagoProperties properties;

    @Value("${app.production.require-webhook-secret:false}")
    private boolean requireWebhookSecretInProduction;

    public boolean validate(String xSignature, String xRequestId, String dataId) {
        String secret = properties.getWebhookSecret();
        boolean secretConfigured = secret != null && !secret.isBlank() && !"YOUR_WEBHOOK_SECRET_HERE".equals(secret.trim());
        if (requireWebhookSecretInProduction && !secretConfigured) {
            log.warn("Producción: MERCADOPAGO_WEBHOOK_SECRET obligatorio pero no configurado. Webhook rechazado.");
            return false;
        }
        if (!secretConfigured) {
            log.debug("Webhook secret no configurado: se acepta (solo desarrollo)");
            return true;
        }
        if (xSignature == null || xSignature.isBlank()) {
            log.warn("Webhook rechazado: falta x-signature");
            return false;
        }
        String ts = null, hash = null;
        for (String part : xSignature.split(",")) {
            int eq = part.indexOf('=');
            if (eq > 0) {
                String k = part.substring(0, eq).trim();
                String v = part.substring(eq + 1).trim();
                if ("ts".equals(k)) ts = v;
                else if ("v1".equals(k)) hash = v;
            }
        }
        if (ts == null || hash == null) {
            log.warn("Webhook rechazado: x-signature sin ts o v1");
            return false;
        }
        String requestId = (xRequestId != null && !xRequestId.isBlank()) ? xRequestId : "";
        String id = (dataId != null && !dataId.isBlank()) ? dataId.toLowerCase() : "";
        String manifest = "id:" + id + ";request-id:" + requestId + ";ts:" + ts + ";";
        String computed = hmacSha256Hex(secret, manifest);
        boolean valid = computed != null && computed.equalsIgnoreCase(hash);
        if (!valid) log.warn("Webhook rechazado: firma inválida");
        return valid;
    }

    private static String hmacSha256Hex(String secret, String message) {
        try {
            Mac mac = Mac.getInstance(HMAC_SHA256);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_SHA256));
            return HexFormat.of().formatHex(mac.doFinal(message.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            log.error("Error HMAC: {}", e.getMessage());
            return null;
        }
    }
}
