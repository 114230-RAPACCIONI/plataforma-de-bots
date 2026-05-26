package com.tomirapaccioni.botplatform.runtime.domain.bot;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Bot {
    private String id;
    private String name;
    private BotType type;
    @Builder.Default
    private Boolean active = true;
    private BotConfig config;
    private String description;
    private Long userId;
}
