package com.tomirapaccioni.botplatform.identity.application.service.impl;

import com.tomirapaccioni.botplatform.identity.application.dto.AuthResponseDTO;
import com.tomirapaccioni.botplatform.identity.application.dto.LoginRequestDTO;
import com.tomirapaccioni.botplatform.identity.application.dto.RefreshTokenRequestDTO;
import com.tomirapaccioni.botplatform.identity.application.dto.RegisterRequestDTO;
import com.tomirapaccioni.botplatform.identity.application.port.TokenProvider;
import com.tomirapaccioni.botplatform.identity.application.service.AuthService;
import com.tomirapaccioni.botplatform.identity.application.service.UserService;
import com.tomirapaccioni.botplatform.identity.domain.User;
import com.tomirapaccioni.botplatform.identity.domain.UserStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

/**
 * Servicio de autenticación del identity-service.
 * Solo maneja usuario y JWT; no crea suscripción ni envía emails
 * (eso lo hará el monolito o notification-service).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final UserService userService;
    private final TokenProvider tokenProvider;

    @Override
    @Transactional
    public AuthResponseDTO register(RegisterRequestDTO request) {
        if (userService.emailExists(request.getEmail())) {
            throw new IllegalArgumentException("El email ya está registrado");
        }
        User user = userService.createUser(request.getEmail(), request.getPassword(), request.getName(), request.getCompany(), request.getPhone());
        String token = tokenProvider.generateToken(user.getId(), user.getEmail());
        String refreshToken = tokenProvider.generateRefreshToken(user.getId(), user.getEmail());
        return AuthResponseDTO.builder().token(token).refreshToken(refreshToken).userId(user.getId()).email(user.getEmail()).name(user.getName()).emailVerified(false).verificationToken(user.getVerificationToken()).build();
    }

    @Override
    @Transactional
    public AuthResponseDTO login(LoginRequestDTO request) {
        Optional<User> userOpt = userService.validateCredentials(request.getEmail(), request.getPassword());
        if (userOpt.isEmpty()) {
            throw new IllegalArgumentException("Credenciales inválidas");
        }
        User user = userOpt.get();
        userService.updateLastLogin(user.getId());
        String token = tokenProvider.generateToken(user.getId(), user.getEmail());
        String refreshToken = tokenProvider.generateRefreshToken(user.getId(), user.getEmail());
        return AuthResponseDTO.builder().token(token).refreshToken(refreshToken).userId(user.getId()).email(user.getEmail()).name(user.getName()).emailVerified(user.isEmailVerified()).build();
    }

    @Override
    public AuthResponseDTO getCurrentUser(String token) {
        Long userId = tokenProvider.extractUserId(token);
        String email = tokenProvider.extractEmail(token);
        if (userId == null || email == null) {
            throw new IllegalArgumentException("Token inválido");
        }
        Optional<User> userOpt = userService.findById(userId);
        if (userOpt.isEmpty()) {
            throw new IllegalArgumentException("Usuario no encontrado");
        }
        User user = userOpt.get();
        if (!tokenProvider.validateToken(token, user.getEmail())) {
            throw new IllegalArgumentException("Token inválido o expirado");
        }
        return AuthResponseDTO.builder().userId(user.getId()).email(user.getEmail()).name(user.getName()).emailVerified(user.isEmailVerified()).build();
    }

    @Override
    public AuthResponseDTO refreshToken(RefreshTokenRequestDTO request) {
        String refreshToken = request.getRefreshToken();
        String email = tokenProvider.extractEmail(refreshToken);
        Long userId = tokenProvider.extractUserId(refreshToken);
        if (email == null || userId == null) {
            throw new IllegalArgumentException("Refresh token inválido");
        }
        Optional<User> userOpt = userService.findById(userId);
        if (userOpt.isEmpty() || !tokenProvider.validateRefreshToken(refreshToken, userOpt.get().getEmail())) {
            throw new IllegalArgumentException("Refresh token inválido o expirado");
        }
        User user = userOpt.get();
        String newToken = tokenProvider.generateToken(user.getId(), user.getEmail());
        String newRefreshToken = tokenProvider.generateRefreshToken(user.getId(), user.getEmail());
        return AuthResponseDTO.builder().token(newToken).refreshToken(newRefreshToken).userId(user.getId()).email(user.getEmail()).name(user.getName()).emailVerified(user.isEmailVerified()).build();
    }

    @Override
    @Transactional
    public void verifyEmail(String token) {
        Optional<User> userOpt = userService.findByVerificationToken(token);
        if (userOpt.isEmpty()) {
            throw new IllegalArgumentException("Token de verificación inválido o expirado");
        }
        User user = userOpt.get();
        if (user.getStatus() != UserStatus.PENDING_VERIFICATION) {
            throw new IllegalArgumentException("El email ya fue verificado");
        }
        user.setStatus(UserStatus.ACTIVE);
        user.setVerificationToken(null);
        userService.save(user);
        log.info("Email verificado para usuario: {}", user.getEmail());
    }

    @Override
    @Transactional
    public void resendVerificationEmail(String email) {
        Optional<User> userOpt = userService.findByEmail(email);
        if (userOpt.isEmpty()) {
            throw new IllegalArgumentException("No existe un usuario con ese email");
        }
        User user = userOpt.get();
        if (user.getStatus() != UserStatus.PENDING_VERIFICATION) {
            throw new IllegalArgumentException("El email ya fue verificado");
        }
        user.setVerificationToken(UUID.randomUUID().toString());
        userService.save(user);
        log.info("Token de verificación regenerado para: {}", email);
    }
}