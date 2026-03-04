package com.tomirapaccioni.botplatform.crm.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResolveContactRequest {

    @NotNull
    private Long userId;

    private String botId;

    @NotBlank
    private String channel;

    @NotBlank
    private String externalId;

    private String displayName;
    private String email;
    private String phone;
}
