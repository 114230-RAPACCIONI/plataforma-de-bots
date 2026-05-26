package com.tomirapaccioni.botplatform.analytics.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AnalyticsUsageDTO {
    private Long userId;
    private long totalMessagesThisMonth;
    private int messageLimit;
    private double usagePercentage;
    private long activeBots;
}
