package com.tomirapaccioni.botplatform.botcatalog.application.dto;

import com.tomirapaccioni.botplatform.botcatalog.domain.BotConfig;
import com.tomirapaccioni.botplatform.botcatalog.domain.BotType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateBotDTO {

    @NotBlank(message = "El ID del bot es requerido")
    @Size(max = 100, message = "El ID no puede superar 100 caracteres")
    private String id;

    @NotBlank(message = "El nombre del bot es requerido")
    @Size(max = 200, message = "El nombre no puede superar 200 caracteres")
    private String name;

    @NotNull(message = "El tipo del bot es requerido")
    private BotType type;

    @Size(max = 1000, message = "La descripción no puede superar 1000 caracteres")
    private String description;

    private Boolean active;

    private BotConfig config;

    /** Opcional: ID de organización. Si se envía, el bot se crea en la org (requiere rol MEMBER+). */
    private Long organizationId;
}
