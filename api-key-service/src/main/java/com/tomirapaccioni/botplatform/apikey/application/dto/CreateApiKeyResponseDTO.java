package com.tomirapaccioni.botplatform.apikey.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateApiKeyResponseDTO {
    private String apiKey;
    private Long keyId;
    private String name;
    @Builder.Default
    private String warning = "⚠️ IMPORTANTE: Guarda esta API Key ahora. No podrás verla de nuevo.";
}
