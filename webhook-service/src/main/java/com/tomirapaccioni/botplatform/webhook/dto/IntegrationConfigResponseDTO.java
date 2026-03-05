package com.tomirapaccioni.botplatform.webhook.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IntegrationConfigResponseDTO {

    private Long id;
    private Long userId;
    private String type;
    private String name;
    private Boolean active;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    /** Config sin secret (por seguridad). Incluye url y events. */
    private String configMasked;
}
