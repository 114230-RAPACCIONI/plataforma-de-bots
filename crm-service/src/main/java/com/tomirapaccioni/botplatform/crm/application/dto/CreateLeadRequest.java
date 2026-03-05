package com.tomirapaccioni.botplatform.crm.application.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CreateLeadRequest {

    @Size(max = 64)
    private String stage;

    @Size(max = 128)
    private String source;

    private Long assignedTo;

    private Integer score;

    @Size(max = 4096)
    private String metadata;
}
