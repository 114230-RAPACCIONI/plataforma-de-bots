package com.tomirapaccioni.botplatform.channel.controller;

import com.tomirapaccioni.botplatform.channel.application.dto.BotMessageRequest;
import com.tomirapaccioni.botplatform.channel.application.port.ChannelAdapter;
import com.tomirapaccioni.botplatform.channel.application.service.ChannelDispatcher;
import com.tomirapaccioni.botplatform.channel.application.service.ChannelMessageProcessor;
import com.tomirapaccioni.botplatform.channel.domain.ChannelConnection;
import com.tomirapaccioni.botplatform.channel.infrastructure.persistence.ChannelConnectionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Optional;

/**
 * Webhook unificado para todos los canales.
 * Ruta: POST /api/channels/webhooks/{channelType}/{connectionId}
 * channelType: telegram, whatsapp, instagram
 *
 * Meta (WhatsApp/Instagram) requiere GET para verificación del webhook:
 * GET con hub.mode, hub.verify_token, hub.challenge → retorna hub.challenge
 */
@Slf4j
@RestController
@RequestMapping("/api/channels/webhooks")
@RequiredArgsConstructor
public class ChannelWebhookController {

    private final ChannelConnectionRepository connectionRepository;
    private final ChannelDispatcher dispatcher;
    private final ChannelMessageProcessor processor;

    @GetMapping("/{channelType}/{connectionId}")
    public ResponseEntity<String> verifyWebhook(
            @PathVariable String channelType,
            @PathVariable Long connectionId,
            @RequestParam(name = "hub.mode", required = false) String mode,
            @RequestParam(name = "hub.verify_token", required = false) String verifyToken,
            @RequestParam(name = "hub.challenge", required = false) String challenge) {
        if (mode != null && "subscribe".equals(mode) && "meta_webhook".equals(verifyToken) && challenge != null) {
            return ResponseEntity.ok(challenge);
        }
        return ResponseEntity.badRequest().build();
    }

    @PostMapping("/{channelType}/{connectionId}")
    public ResponseEntity<Void> handleWebhook(
            @PathVariable String channelType,
            @PathVariable Long connectionId,
            @RequestBody String payload) {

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
