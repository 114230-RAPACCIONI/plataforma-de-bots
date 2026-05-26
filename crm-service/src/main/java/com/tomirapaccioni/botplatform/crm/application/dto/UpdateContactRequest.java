package com.tomirapaccioni.botplatform.crm.application.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class UpdateContactRequest {

    @Size(max = 255)
    private String displayName;

    @Size(max = 255)
    private String email;

    @Size(max = 64)
    private String phone;

    /** JSON con campos personalizados y otros atributos (se guarda en Contact.metadata). */
    @Size(max = 4096)
    private String metadata;
}
