package com.tomirapaccioni.botplatform.runtime.controller;

import com.tomirapaccioni.botplatform.runtime.application.dto.BotRequestDTO;
import com.tomirapaccioni.botplatform.runtime.application.dto.BotResponseDTO;
import com.tomirapaccioni.botplatform.runtime.application.orchestrator.BotOrchestrator;
import com.tomirapaccioni.botplatform.runtime.application.port.SecurityContextProvider;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Recibe POST /api/bot/message desde el gateway (monolito) con X-Internal-Key y X-User-Id.
 */
@Slf4j
@RestController
@RequestMapping("/api/bot")
@RequiredArgsConstructor
public class BotMessageController {

    private final BotOrchestrator botOrchestrator;
    private final SecurityContextProvider securityContextProvider;

    @PostMapping("/message")
    public ResponseEntity<BotResponseDTO> processMessage(@Valid @RequestBody BotRequestDTO request) {
        if (securityContextProvider.getCurrentUserId() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        log.info("Procesando mensaje para bot: {}, usuario: {}", request.getBotId(), request.getUserId());
        try {
            BotResponseDTO response = botOrchestrator.processMessage(request);
            HttpStatus status = Boolean.TRUE.equals(response.getSuccess()) ? HttpStatus.OK : HttpStatus.BAD_REQUEST;
            return ResponseEntity.status(status).body(response);
        } catch (Exception e) {
            log.error("Error al procesar mensaje: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(BotResponseDTO.builder()
                            .success(false)
                            .errorMessage("Error interno del servidor")
                            .errorCode("INTERNAL_SERVER_ERROR")
                            .timestamp(LocalDateTime.now())
                            .build());
        }
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of("status", "UP", "service", "bot-runtime-service"));
    }
}
