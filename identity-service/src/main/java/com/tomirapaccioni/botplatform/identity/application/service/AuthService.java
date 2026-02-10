package com.tomirapaccioni.botplatform.identity.application.service;

import com.tomirapaccioni.botplatform.identity.application.dto.AuthResponseDTO;
import com.tomirapaccioni.botplatform.identity.application.dto.LoginRequestDTO;
import com.tomirapaccioni.botplatform.identity.application.dto.RefreshTokenRequestDTO;
import com.tomirapaccioni.botplatform.identity.application.dto.RegisterRequestDTO;

public interface AuthService {

    AuthResponseDTO register(RegisterRequestDTO request);

    AuthResponseDTO login(LoginRequestDTO request);

    AuthResponseDTO getCurrentUser(String token);

    AuthResponseDTO refreshToken(RefreshTokenRequestDTO request);

    void verifyEmail(String token);

    void resendVerificationEmail(String email);
}
