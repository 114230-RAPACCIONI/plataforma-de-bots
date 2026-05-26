package com.tomirapaccioni.botplatform.runtime.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BotResponseDTO {

    private String message;
    private String sessionId;
    private Boolean success;
    private String errorMessage;
    private String errorCode;
    private LocalDateTime timestamp;
    private Object actionResult;
    private Boolean requiresConfirmation;
    private String confirmationMessage;
    private Boolean requiresMoreInfo;
    private String requiredInfoType;
    private Map<String, Object> metadata;
}
