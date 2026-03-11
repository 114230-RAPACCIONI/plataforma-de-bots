package com.tomirapaccioni.botplatform.crm.application.dto;

import com.tomirapaccioni.botplatform.crm.domain.CustomFieldScope;
import com.tomirapaccioni.botplatform.crm.domain.CustomFieldType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CustomFieldDefinitionRequest {

    @NotNull(message = "scope es obligatorio (CONTACT o LEAD)")
    private CustomFieldScope scope;

    @NotBlank(message = "fieldKey es obligatorio")
    @Size(min = 1, max = 64)
    private String fieldKey;

    @NotBlank(message = "label es obligatorio")
    @Size(max = 128)
    private String label;

    @NotNull(message = "fieldType es obligatorio (TEXT, NUMBER, DATE, SELECT)")
    private CustomFieldType fieldType;

    private Boolean required;

    /** Para SELECT: JSON array de opciones. Ej: ["Opción A","Opción B"] */
    @Size(max = 2000)
    private String options;

    private Integer position;
}
