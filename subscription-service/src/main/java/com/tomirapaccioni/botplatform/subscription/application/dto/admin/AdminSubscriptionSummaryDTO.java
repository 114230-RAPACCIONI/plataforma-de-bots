package com.tomirapaccioni.botplatform.subscription.application.dto.admin;

import com.tomirapaccioni.botplatform.subscription.domain.Subscription;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class AdminSubscriptionSummaryDTO {

    private Long id;
    private Long userId;
    private Long organizationId;
    private String plan;
    private String status;
    private LocalDateTime startDate;
    private LocalDateTime endDate;
    private LocalDateTime nextBillingDate;
    private LocalDateTime createdAt;

    public static AdminSubscriptionSummaryDTO from(Subscription s) {
        return AdminSubscriptionSummaryDTO.builder()
                .id(s.getId())
                .userId(s.getUserId())
                .organizationId(s.getOrganizationId())
                .plan(s.getPlan() != null ? s.getPlan().name() : null)
                .status(s.getStatus() != null ? s.getStatus().name() : null)
                .startDate(s.getStartDate())
                .endDate(s.getEndDate())
                .nextBillingDate(s.getNextBillingDate())
                .createdAt(s.getCreatedAt())
                .build();
    }
}
