package com.tomirapaccioni.botplatform.runtime.domain.intent;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IntentResult {
    private Intent primaryIntent;
    private List<Intent> alternativeIntents;
    private String detectionMethod;
    private Boolean requiresConfirmation;
    private String confirmationMessage;
    private Boolean success;
    private String errorMessage;

    public static IntentResult success(Intent intent, String detectionMethod) {
        return IntentResult.builder()
                .primaryIntent(intent)
                .detectionMethod(detectionMethod)
                .success(true)
                .requiresConfirmation(intent.getRequiresConfirmation() != null && intent.getRequiresConfirmation())
                .build();
    }

    public static IntentResult failure(String errorMessage) {
        return IntentResult.builder().success(false).errorMessage(errorMessage).build();
    }
}
