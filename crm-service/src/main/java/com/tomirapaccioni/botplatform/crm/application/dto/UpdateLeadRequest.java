package com.tomirapaccioni.botplatform.crm.application.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class UpdateLeadRequest {

    @Size(max = 64)
    private String stage;

    private Long assignedTo;
}
