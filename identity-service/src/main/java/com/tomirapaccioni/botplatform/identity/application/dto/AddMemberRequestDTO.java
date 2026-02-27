package com.tomirapaccioni.botplatform.identity.application.dto;

import com.tomirapaccioni.botplatform.identity.domain.OrganizationRole;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AddMemberRequestDTO {

    /** Email o ID de usuario del invitado */
    @NotBlank(message = "emailOrUserId es requerido")
    private String emailOrUserId;

    @NotNull(message = "role es requerido")
    private OrganizationRole role;
}
