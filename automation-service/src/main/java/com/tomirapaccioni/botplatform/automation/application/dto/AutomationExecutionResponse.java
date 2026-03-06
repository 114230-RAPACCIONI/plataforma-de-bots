package com.tomirapaccioni.botplatform.automation.application.dto;

import com.tomirapaccioni.botplatform.automation.domain.AutomationExecution;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AutomationExecutionResponse {

    private Long id;
    private Long ruleId;
    private String eventId;
    private AutomationExecution.ExecutionStatus status;
    private LocalDateTime executedAt;
    private String errorMessage;
}
