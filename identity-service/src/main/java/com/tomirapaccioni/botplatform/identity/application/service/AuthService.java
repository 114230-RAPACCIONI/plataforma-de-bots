package com.tomirapaccioni.botplatform.identity.application.service;

import com.tomirapaccioni.botplatform.identity.application.dto.*;

public interface AuthService {

    /**
     * Indica si el email está registrado y si ya verificó (sirve para mostrar mensajes en registro/login).
     */
    CheckEmailResponseDTO checkEmail(String email);

    /**
     * Elimina la cuenta si está en PENDING_VERIFICATION; así el usuario puede volver a registrarse.
     */
    void removeUnverifiedAccount(String email);

    AuthResponseDTO register(RegisterRequestDTO request);

    AuthResponseDTO login(LoginRequestDTO request);

    AuthResponseDTO getCurrentUser(String token);

    AuthResponseDTO refreshToken(RefreshTokenRequestDTO request);

    void verifyEmail(String token);

    void resendVerificationEmail(String email);

    void forgotPassword(ForgotPasswordRequestDTO request);

    void resetPassword(ResetPasswordRequestDTO request);

    void changePassword(Long userId, ChangePasswordRequestDTO request);

    /** Logout puntual: revoca el refresh token recibido. */
    void logout(String refreshToken);

    /** Logout-all: revoca todos los refresh tokens del usuario (cambio password, sospecha). */
    int logoutAll(Long userId);
}
