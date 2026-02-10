package com.tomirapaccioni.botplatform.botcatalog.application.dto;

import com.tomirapaccioni.botplatform.botcatalog.domain.BotConfig;
import com.tomirapaccioni.botplatform.botcatalog.domain.BotType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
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
    private String id;

    @NotBlank(message = "El nombre del bot es requerido")
    private String name;

    @NotNull(message = "El tipo del bot es requerido")
    private BotType type;

    private String description;

    private Boolean active;

    private BotConfig config;
}
