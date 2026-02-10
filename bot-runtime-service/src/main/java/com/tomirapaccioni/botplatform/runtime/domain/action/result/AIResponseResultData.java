package com.tomirapaccioni.botplatform.runtime.domain.action.result;

import com.tomirapaccioni.botplatform.runtime.domain.action.ActionResultData;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AIResponseResultData implements ActionResultData {
    private Integer tokensUsed;
    private String modelUsed;
    private Long generationTimeMs;
    private Integer promptTokens;
    private Integer completionTokens;
}
