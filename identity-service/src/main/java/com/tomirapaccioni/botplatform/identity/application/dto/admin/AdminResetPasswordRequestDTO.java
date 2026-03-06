package com.tomirapaccioni.botplatform.identity.application.dto.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AdminResetPasswordRequestDTO {

    @NotBlank(message = "newPassword is required")
    @Size(min = 6, message = "Password must be at least 6 characters")
    private String newPassword;
}
