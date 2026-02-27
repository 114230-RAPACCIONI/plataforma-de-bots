package com.tomirapaccioni.botplatform.runtime.domain.bot;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BotConfig {
    private String systemPrompt;
    private Double temperature;
    private Integer maxTokens;
    private String model;
    @Builder.Default
    private Map<String, String> customParams = Map.of();
    @Builder.Default
    private Boolean maintainContext = true;
    private Integer maxContextMessages;
    @Builder.Default
    private Boolean ragEnabled = false;
    @Builder.Default
    private Integer ragTopK = 5;
}
