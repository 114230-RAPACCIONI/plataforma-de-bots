package com.tomirapaccioni.botplatform.crm.application.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class CreateLeadInternalRequest {

    @NotNull
    private Long contactId;

    @NotNull
    private Long userId;

    private String stage;
    private String source;
    private Long assignedTo;
}
