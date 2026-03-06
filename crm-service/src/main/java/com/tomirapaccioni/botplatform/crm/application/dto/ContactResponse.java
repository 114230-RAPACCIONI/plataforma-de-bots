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
public class ContactResponse {

    private Long id;
    private Long userId;
    private String botId;
    private String displayName;
    private String email;
    private String phone;
    private String metadata;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
