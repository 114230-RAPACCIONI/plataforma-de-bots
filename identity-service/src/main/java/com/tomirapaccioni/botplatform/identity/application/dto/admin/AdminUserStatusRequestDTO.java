package com.tomirapaccioni.botplatform.identity.application.dto.admin;

import com.tomirapaccioni.botplatform.identity.domain.UserStatus;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AdminUserStatusRequestDTO {

    @NotNull(message = "status is required")
    private UserStatus status;
}
