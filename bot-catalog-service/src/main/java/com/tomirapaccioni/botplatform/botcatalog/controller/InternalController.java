package com.tomirapaccioni.botplatform.botcatalog.controller;

import com.tomirapaccioni.botplatform.botcatalog.application.service.BotCatalogApplicationService;
import com.tomirapaccioni.botplatform.botcatalog.domain.Bot;
import com.tomirapaccioni.botplatform.botcatalog.domain.BotConfig;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Endpoints internos para el monolito/bot-runtime (X-Internal-Key).
 */
@RestController
@RequestMapping("/api/internal")
@RequiredArgsConstructor
public class InternalController {

    private final BotCatalogApplicationService botCatalogService;

    @Value("${app.internal.key:}")
    private String internalKey;

    private boolean isInternalRequest(String key) {
        return key != null && (internalKey == null || internalKey.isBlank() || key.equals(internalKey));
    }

    @GetMapping("/bots/{botId}")
    public ResponseEntity<Bot> getBot(@PathVariable String botId, @RequestHeader(value = "X-Internal-Key", required = false) String key) {
        if (!isInternalRequest(key)) return ResponseEntity.status(401).build();
        return botCatalogService.getBotById(botId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/bots/{botId}/active")
    public ResponseEntity<Map<String, Boolean>> isBotActive(@PathVariable String botId, @RequestHeader(value = "X-Internal-Key", required = false) String key) {
        if (!isInternalRequest(key)) return ResponseEntity.status(401).build();
        boolean active = botCatalogService.isBotActive(botId);
        return ResponseEntity.ok(Map.of("active", active));
    }

    @GetMapping("/bots/{botId}/config")
    public ResponseEntity<BotConfig> getBotConfig(@PathVariable String botId, @RequestHeader(value = "X-Internal-Key", required = false) String key) {
        if (!isInternalRequest(key)) return ResponseEntity.status(401).build();
        return botCatalogService.getBotConfig(botId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/bots/by-user/{userId}")
    public ResponseEntity<List<Bot>> getBotsByUserId(@PathVariable Long userId, @RequestHeader(value = "X-Internal-Key", required = false) String key) {
        if (!isInternalRequest(key)) return ResponseEntity.status(401).build();
        return ResponseEntity.ok(botCatalogService.getBotsByUserId(userId));
    }
}
