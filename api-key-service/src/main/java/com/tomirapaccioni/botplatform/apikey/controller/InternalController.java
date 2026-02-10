package com.tomirapaccioni.botplatform.apikey.controller;

import com.tomirapaccioni.botplatform.apikey.application.dto.ValidateApiKeyResponseDTO;
import com.tomirapaccioni.botplatform.apikey.application.service.ApiKeyApplicationService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/internal")
@RequiredArgsConstructor
public class InternalController {

    private final ApiKeyApplicationService service;

    @Value("${app.internal.key:}")
    private String internalKey;

    @PostMapping("/validate")
    public ResponseEntity<?> validateApiKey(
            @RequestBody Map<String, String> body,
            @RequestHeader(value = "X-Internal-Key", required = false) String key) {
        if (!isValidKey(key)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Invalid or missing X-Internal-Key"));
        }
        String apiKey = body != null ? body.get("apiKey") : null;
        if (apiKey == null || apiKey.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "apiKey required"));
        }
        return service.validateApiKey(apiKey.trim())
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    private boolean isValidKey(String key) {
        if (internalKey == null || internalKey.isBlank()) return true;
        return key != null && key.equals(internalKey);
    }
}
