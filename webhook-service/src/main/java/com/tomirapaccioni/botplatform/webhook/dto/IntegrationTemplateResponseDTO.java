package com.tomirapaccioni.botplatform.webhook.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IntegrationTemplateResponseDTO {

    private Long id;
    private String type;
    private String name;
    private String description;
    private String documentationUrl;
    private List<String> defaultEvents;
}
