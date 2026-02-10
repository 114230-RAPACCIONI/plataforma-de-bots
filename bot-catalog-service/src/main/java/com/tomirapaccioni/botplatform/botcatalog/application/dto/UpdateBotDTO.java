package com.tomirapaccioni.botplatform.botcatalog.application.dto;

import com.tomirapaccioni.botplatform.botcatalog.domain.BotConfig;
import com.tomirapaccioni.botplatform.botcatalog.domain.BotType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateBotDTO {

    private String name;
    private BotType type;
    private String description;
    private Boolean active;
    private BotConfig config;
}
