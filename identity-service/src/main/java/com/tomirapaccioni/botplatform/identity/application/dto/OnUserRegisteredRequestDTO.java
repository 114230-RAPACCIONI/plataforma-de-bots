package com.tomirapaccioni.botplatform.identity.application.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Body para POST /api/internal/on-user-registered (tras registro en identity).
 * El frontend lo envía con JWT; identity crea suscripción inicial y envía email de verificación.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class OnUserRegisteredRequestDTO {

    @NotNull
    private Long userId;

    @NotBlank
    @Email
    private String email;

    @NotBlank
    private String name;

    @NotBlank
    private String verificationToken;
}
