package com.tomirapaccioni.botplatform.apikey.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ValidateApiKeyResponseDTO {
    private Long userId;
    private String botId;
    private Long keyId;
}
