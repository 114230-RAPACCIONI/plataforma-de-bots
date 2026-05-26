package com.tomirapaccioni.botplatform.payment.application.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Value;

@Value
@Builder
public class CreatePreferenceResult {
    @JsonProperty("preference_url")
    String preferenceUrl;
    String plan;
    String amount;
    String currency;
}
