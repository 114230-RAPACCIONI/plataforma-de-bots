package com.tomirapaccioni.botplatform.channel.infrastructure.security;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Validador de webhooks de Meta (WhatsApp Cloud API, Instagram Messenger).
 *
 * Verificacion:
 *   - GET /webhooks/...?hub.verify_token=...  -> debe coincidir con {@code META_VERIFY_TOKEN}.
 *   - POST /webhooks/... con header X-Hub-Signature-256: sha256=<hex>
 *     -> HMAC-SHA256 sobre el raw body con {@code META_APP_SECRET}.
 *
 * Fail-secure: si los secretos NO estan configurados, este validador rechaza por defecto en prod.
 * En dev (perfil docker/default) se permite pasar para facilitar pruebas, con un WARN.
 */
@Slf4j
@Component
public class MetaWebhookValidator {

    private static final String HMAC_SHA256 = "HmacSHA256";
    private static final String SIG_PREFIX = "sha256=";

    @Value("${meta.verify-token:}")
    private String verifyToken;

    @Value("${meta.app-secret:}")
    private String appSecret;

    @Value("${app.production.require-webhook-secret:false}")
    private boolean requireSecretsInProduction;

    /** Verifica el verify_token del handshake inicial de Meta (GET). */
    public boolean verifyToken(String mode, String tokenFromRequest, String challenge) {
        if (mode == null || !"subscribe".equals(mode)) return false;
        if (challenge == null) return false;
        if (verifyToken == null || verifyToken.isBlank()) {
            if (requireSecretsInProduction) {
                log.warn("Webhook Meta GET rechazado: META_VERIFY_TOKEN no configurado en prod.");
                return false;
            }
            log.warn("META_VERIFY_TOKEN no configurado; aceptando GET en modo desarrollo.");
            return true;
        }
        return constantTimeEquals(verifyToken, tokenFromRequest);
    }

    /**
     * Valida la firma HMAC-SHA256 del payload entrante.
     * @param rawBody bytes EXACTOS del request body (sin re-encoding).
     * @param signatureHeader valor del header X-Hub-Signature-256 (formato: "sha256=hex").
     */
    public boolean validateSignature(byte[] rawBody, String signatureHeader) {
        if (appSecret == null || appSecret.isBlank()) {
            if (requireSecretsInProduction) {
                log.warn("Webhook Meta POST rechazado: META_APP_SECRET no configurado en prod.");
                return false;
            }
            log.warn("META_APP_SECRET no configurado; aceptando POST en modo desarrollo.");
            return true;
        }
        if (signatureHeader == null || !signatureHeader.startsWith(SIG_PREFIX)) {
            log.warn("Webhook Meta POST rechazado: falta o invalido X-Hub-Signature-256.");
            return false;
        }
        String expected = signatureHeader.substring(SIG_PREFIX.length()).trim();
        String computed = hmacSha256Hex(appSecret, rawBody);
        if (computed == null) return false;
        boolean ok = constantTimeEquals(expected, computed);
        if (!ok) log.warn("Webhook Meta POST rechazado: firma HMAC invalida.");
        return ok;
    }

    private static String hmacSha256Hex(String secret, byte[] data) {
        try {
            Mac mac = Mac.getInstance(HMAC_SHA256);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_SHA256));
            return HexFormat.of().formatHex(mac.doFinal(data));
        } catch (NoSuchAlgorithmException | java.security.InvalidKeyException e) {
            log.error("Error calculando HMAC: {}", e.getMessage());
            return null;
        }
    }

    /** Comparacion constante en tiempo para evitar timing attacks sobre el secret. */
    private static boolean constantTimeEquals(String a, String b) {
        if (a == null || b == null) return false;
        byte[] ab = a.getBytes(StandardCharsets.UTF_8);
        byte[] bb = b.getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(ab, bb);
    }
}
