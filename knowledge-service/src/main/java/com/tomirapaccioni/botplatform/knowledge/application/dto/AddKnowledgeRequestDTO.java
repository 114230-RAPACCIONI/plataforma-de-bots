package com.tomirapaccioni.botplatform.knowledge.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AddKnowledgeRequestDTO {

    @NotBlank(message = "El texto es requerido")
    @Size(max = 100_000, message = "El texto no puede superar 100000 caracteres")
    private String text;
}
