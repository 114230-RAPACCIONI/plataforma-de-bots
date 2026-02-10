package com.tomirapaccioni.botplatform.payment.infrastructure.identity;

import com.tomirapaccioni.botplatform.payment.application.dto.MeResponseDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

/**
 * Cliente para identity-service: obtiene datos del usuario (email) con el JWT.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class IdentityClient {

    private final RestTemplate restTemplate;

    @Value("${app.identity.url:}")
    private String identityUrl;

    public MeResponseDTO getMe(String bearerToken) {
        if (identityUrl == null || identityUrl.isBlank()) {
            log.warn("app.identity.url no configurado");
            return null;
        }
        try {
            String url = identityUrl.trim().replaceAll("/$", "") + "/api/auth/me";
            HttpHeaders headers = new HttpHeaders();
            headers.set("Authorization", bearerToken != null && bearerToken.startsWith("Bearer ") ? bearerToken : "Bearer " + bearerToken);
            HttpEntity<Void> entity = new HttpEntity<>(headers);
            MeResponseDTO body = restTemplate.exchange(url, HttpMethod.GET, entity, MeResponseDTO.class).getBody();
            return body;
        } catch (Exception e) {
            log.warn("Error llamando a identity /me: {}", e.getMessage());
            return null;
        }
    }
}
