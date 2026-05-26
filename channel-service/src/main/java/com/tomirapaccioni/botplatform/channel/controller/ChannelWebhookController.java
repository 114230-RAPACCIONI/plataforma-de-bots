package com.tomirapaccioni.botplatform.channel.controller;

import com.tomirapaccioni.botplatform.channel.application.dto.BotMessageRequest;
import com.tomirapaccioni.botplatform.channel.application.port.ChannelAdapter;
import com.tomirapaccioni.botplatform.channel.application.service.ChannelDispatcher;
import com.tomirapaccioni.botplatform.channel.application.service.ChannelMessageProcessor;
import com.tomirapaccioni.botplatform.channel.domain.ChannelConnection;
import com.tomirapaccioni.botplatform.channel.infrastructure.persistence.ChannelConnectionRepository;
import com.tomirapaccioni.botplatform.channel.infrastructure.security.MetaWebhookValidator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.Set;

/**
 * Webhook unificado para todos los canales.
 * Ruta: POST /api/channels/webhooks/{channelType}/{connectionId}
 * channelType: telegram, whatsapp, instagram
 *
 * Meta (WhatsApp/Instagram) requiere:
 *   - GET para verificación inicial del webhook (hub.mode, hub.verify_token, hub.challenge).
 *   - POST con header X-Hub-Signature-256 (HMAC-SHA256 con META_APP_SECRET).
 */
@Slf4j
@RestController
@RequestMapping("/api/channels/webhooks")
@RequiredArgsConstructor
public class ChannelWebhookController {

    /** Canales de Meta que requieren validacion HMAC del payload entrante. */
    private static final Set<String> META_CHANNELS = Set.of("whatsapp", "instagram");

    private final ChannelConnectionRepository connectionRepository;
    private final ChannelDispatcher dispatcher;
    private final ChannelMessageProcessor processor;
    private final MetaWebhookValidator metaWebhookValidator;

    @GetMapping("/{channelType}/{connectionId}")
    public ResponseEntity<String> verifyWebhook(
            @PathVariable String channelType,
            @PathVariable Long connectionId,
            @RequestParam(name = "hub.mode", required = false) String mode,
            @RequestParam(name = "hub.verify_token", required = false) String verifyToken,
            @RequestParam(name = "hub.challenge", required = false) String challenge) {
        if (!META_CHANNELS.contains(channelType.toLowerCase())) {
            return ResponseEntity.badRequest().build();
        }
        if (metaWebhookValidator.verifyToken(mode, verifyToken, challenge)) {
            return ResponseEntity.ok(challenge);
        }
        return ResponseEntity.status(403).build();
    }

    /**
     * Entrada del webhook. Para canales de Meta, valida la firma HMAC antes de procesar.
     * El body se recibe como byte[] para preservar los bytes exactos firmados por Meta.
     */
    @PostMapping("/{channelType}/{connectionId}")
    public ResponseEntity<Void> handleWebhook(
            @PathVariable String channelType,
            @PathVariable Long connectionId,
            @RequestHeader(name = "X-Hub-Signature-256", required = false) String signature,
            @RequestBody byte[] rawBody) {

        if (META_CHANNELS.contains(channelType.toLowerCase())) {
            if (!metaWebhookValidator.validateSignature(rawBody, signature)) {
                log.warn("Webhook {} connectionId={} rechazado: firma HMAC invalida.", channelType, connectionId);
                return ResponseEntity.status(401).build();
            }
        }

        var connOpt = connectionRepository.findByIdAndStatus(connectionId, "CONNECTED");
        if (connOpt.isEmpty()) {
            log.debug("Conexión no encontrada o no conectada: {}", connectionId);
            return ResponseEntity.notFound().build();
        }
        ChannelConnection conn = connOpt.get();
        if (!channelType.equalsIgnoreCase(conn.getChannelType())) {
            return ResponseEntity.badRequest().build();
        }

        Optional<ChannelAdapter> adapterOpt = dispatcher.getAdapter(channelType);
        if (adapterOpt.isEmpty()) {
            log.warn("Canal no soportado: {}", channelType);
            return ResponseEntity.badRequest().build();
        }

        ChannelAdapter adapter = adapterOpt.get();
        String payload = new String(rawBody, StandardCharsets.UTF_8);
        BotMessageRequest request = adapter.normalize(payload, conn);
        if (request == null) {
            return ResponseEntity.ok().build();
        }

        var result = processor.process(request, conn);
        if (result.success() && result.message() != null && !result.message().isBlank()) {
            adapter.sendMessage(conn, request.getSessionId(), result.message());
        }
        return ResponseEntity.ok().build();
    }
}
