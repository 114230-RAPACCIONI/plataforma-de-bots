package com.tomirapaccioni.botplatform.crm.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LeadResponse {

    private Long id;
    private Long contactId;
    private String stage;
    private String source;
    private Long assignedTo;
    private Integer score;
    private String metadata;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
