package com.tomirapaccioni.botplatform.apikey.application.dto;

import com.tomirapaccioni.botplatform.apikey.domain.ApiKey;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApiKeyResponseDTO {

    private Long id;
    private Long userId;
    private String botId;
    private String name;
    private Boolean active;
    private LocalDateTime lastUsedAt;
    private LocalDateTime expiresAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static ApiKeyResponseDTO from(ApiKey key) {
        if (key == null) return null;
        return ApiKeyResponseDTO.builder()
                .id(key.getId())
                .userId(key.getUserId())
                .botId(key.getBotId())
                .name(key.getName())
                .active(key.getActive())
                .lastUsedAt(key.getLastUsedAt())
                .expiresAt(key.getExpiresAt())
                .createdAt(key.getCreatedAt())
                .updatedAt(key.getUpdatedAt())
                .build();
    }
}
