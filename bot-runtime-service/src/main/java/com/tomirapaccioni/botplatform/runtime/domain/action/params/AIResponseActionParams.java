package com.tomirapaccioni.botplatform.runtime.domain.action.params;

import com.tomirapaccioni.botplatform.runtime.domain.action.ActionParams;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AIResponseActionParams implements ActionParams {
    private String systemPrompt;
    private Double temperature;
    private Integer maxTokens;
    private String model;
    private Boolean ragEnabled;
    private Integer ragTopK;
}
