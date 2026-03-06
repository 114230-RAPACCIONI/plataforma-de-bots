package com.tomirapaccioni.botplatform.botcatalog.application.dto.admin;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AdminBotActiveRequestDTO {

    @NotNull(message = "active is required")
    private Boolean active;
}
