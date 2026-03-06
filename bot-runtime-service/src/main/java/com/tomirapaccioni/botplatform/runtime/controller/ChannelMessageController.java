package com.tomirapaccioni.botplatform.runtime.controller;

import com.tomirapaccioni.botplatform.runtime.application.dto.BotRequestDTO;
import com.tomirapaccioni.botplatform.runtime.application.dto.BotResponseDTO;
import com.tomirapaccioni.botplatform.runtime.application.orchestrator.BotOrchestrator;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Endpoint interno para procesar mensajes de canales (Telegram, WhatsApp, etc.).
 * Invocado por channel-service con X-Internal-Key. El userId viene en el body.
 */
@Slf4j
@RestController
@RequestMapping("/api/internal/bot")
@RequiredArgsConstructor
public class ChannelMessageController {

    private final BotOrchestrator botOrchestrator;

    @PostMapping("/process-channel-message")
    public ResponseEntity<BotResponseDTO> processChannelMessage(@Valid @RequestBody BotRequestDTO request) {
        Long userId = parseUserId(request.getUserId());
        if (userId == null) {
            return ResponseEntity.badRequest()
                    .body(BotResponseDTO.builder()
                            .success(false)
                            .errorCode("INVALID_USER_ID")
                            .errorMessage("userId inválido en el body")
                            .timestamp(LocalDateTime.now())
                            .build());
        }
        setSecurityContext(userId);
        try {
            BotResponseDTO response = botOrchestrator.processMessage(request);
            HttpStatus status = Boolean.TRUE.equals(response.getSuccess()) ? HttpStatus.OK : HttpStatus.BAD_REQUEST;
            return ResponseEntity.status(status).body(response);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private Long parseUserId(String userIdStr) {
        if (userIdStr == null || userIdStr.isBlank()) return null;
        try {
            return Long.parseLong(userIdStr.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void setSecurityContext(Long userId) {
        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                userId, null, Collections.emptyList());
        SecurityContextHolder.getContext().setAuthentication(auth);
    }
}
