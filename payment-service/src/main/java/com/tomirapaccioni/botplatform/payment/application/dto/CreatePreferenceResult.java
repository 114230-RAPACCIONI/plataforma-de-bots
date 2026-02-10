package com.tomirapaccioni.botplatform.payment.application.dto;

import lombok.Builder;
import lombok.Value;

@Value
@Builder
public class CreatePreferenceResult {
    String preferenceUrl;
    String plan;
    String amount;
    String currency;
}
