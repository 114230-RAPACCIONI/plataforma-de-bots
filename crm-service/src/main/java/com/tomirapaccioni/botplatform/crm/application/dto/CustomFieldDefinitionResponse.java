package com.tomirapaccioni.botplatform.crm.application.dto;

import com.tomirapaccioni.botplatform.crm.domain.CustomFieldScope;
import com.tomirapaccioni.botplatform.crm.domain.CustomFieldType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomFieldDefinitionResponse {

    private Long id;
    private Long userId;
    private CustomFieldScope scope;
    private String fieldKey;
    private String label;
    private CustomFieldType fieldType;
    private Boolean required;
    private String options;
    private Integer position;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
