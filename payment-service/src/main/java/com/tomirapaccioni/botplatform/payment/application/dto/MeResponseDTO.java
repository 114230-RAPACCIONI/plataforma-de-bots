package com.tomirapaccioni.botplatform.payment.application.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class MeResponseDTO {
    @JsonProperty("userId")
    private Long userId;
    private String email;
    private String name;
}
