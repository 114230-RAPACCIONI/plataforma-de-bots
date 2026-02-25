package com.tomirapaccioni.botplatform.botcatalog.application.dto;

import com.tomirapaccioni.botplatform.botcatalog.domain.BotConfig;
import com.tomirapaccioni.botplatform.botcatalog.domain.BotType;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateBotDTO {

    @Size(max = 200, message = "El nombre no puede superar 200 caracteres")
    private String name;
    private BotType type;
    @Size(max = 1000, message = "La descripción no puede superar 1000 caracteres")
    private String description;
    private Boolean active;
    private BotConfig config;
}
