package com.tomirapaccioni.botplatform.payment.application.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class MeResponseDTO {
    private Long id;
    private String email;
    private String name;
}
