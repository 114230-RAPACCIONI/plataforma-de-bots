package com.tomirapaccioni.botplatform.identity.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Respuesta de check-email: indica si el email está registrado y si ya verificó.
 * "Registrado y listo para login" = registered && emailVerified.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CheckEmailResponseDTO {

    private boolean registered;
    private boolean emailVerified;
}
