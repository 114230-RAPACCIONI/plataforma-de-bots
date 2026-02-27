package com.tomirapaccioni.botplatform.identity.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CreateOrganizationRequestDTO {

    @NotBlank(message = "El nombre es requerido")
    @Size(max = 200)
    private String name;

    @Size(max = 100)
    private String slug;
}
