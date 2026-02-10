package com.tomirapaccioni.botplatform.botcatalog.domain;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.HashMap;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Embeddable
public class BotConfig {

    @Column(name = "config_system_prompt", length = 2000)
    private String systemPrompt;

    @Column(name = "config_temperature")
    private Double temperature;

    @Column(name = "config_max_tokens")
    private Integer maxTokens;

    @Column(name = "config_model", length = 100)
    private String model;

    @ElementCollection
    @CollectionTable(name = "bot_custom_params", joinColumns = @JoinColumn(name = "bot_id"))
    @MapKeyColumn(name = "param_key")
    @Column(name = "param_value")
    @Builder.Default
    private Map<String, String> customParams = new HashMap<>();

    @Column(name = "config_maintain_context")
    @Builder.Default
    private Boolean maintainContext = true;

    @Column(name = "config_max_context_messages")
    private Integer maxContextMessages;
}
