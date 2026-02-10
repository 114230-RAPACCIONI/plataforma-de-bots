package com.tomirapaccioni.botplatform.identity.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuthResponseDTO {

    private String token;
    private String refreshToken;
    @Builder.Default
    private String tokenType = "Bearer";
    private Long userId;
    private String email;
    private String name;
    private Boolean emailVerified;

    /**
     * Solo presente en registro; para que el BFF/monolito envíe el email de verificación.
     */
    private String verificationToken;
}
