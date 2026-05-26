package com.tomirapaccioni.botplatform.identity.application.service.impl;

import com.tomirapaccioni.botplatform.identity.application.dto.*;
import com.tomirapaccioni.botplatform.identity.domain.UserStatus;
import com.tomirapaccioni.botplatform.identity.application.exception.UnauthorizedException;
import com.tomirapaccioni.botplatform.identity.application.port.TokenProvider;
import com.tomirapaccioni.botplatform.identity.application.service.AuthService;
import com.tomirapaccioni.botplatform.identity.application.service.RefreshTokenService;
import com.tomirapaccioni.botplatform.identity.application.service.UserService;
import com.tomirapaccioni.botplatform.identity.domain.PasswordResetToken;
import com.tomirapaccioni.botplatform.identity.domain.User;
import com.tomirapaccioni.botplatform.identity.infrastructure.integration.AuditClient;
import com.tomirapaccioni.botplatform.identity.infrastructure.integration.NotificationServiceClient;
import com.tomirapaccioni.botplatform.identity.infrastructure.persistence.PasswordResetTokenRepository;
import com.tomirapaccioni.botplatform.logging.LoggingUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Servicio de autenticaci?n del identity-service.
 * Solo maneja usuario y JWT; no crea suscripci?n ni env?a emails
 * (eso lo har? el monolito o notification-service).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final UserService userService;
    private final TokenProvider tokenProvider;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final NotificationServiceClient notificationClient;
    private final PasswordEncoder passwordEncoder;
    private final AuditClient auditClient;
    private final RefreshTokenService refreshTokenService;

    @Value("${app.frontend.base-url:http://localhost:4200}")
    private String frontendBaseUrl;

    @Value("${app.verification.base-url:http://localhost:8080}")
    private String verificationBaseUrl;

    private static final int PASSWORD_RESET_EXPIRATION_HOURS = 1;

    @Override
    public CheckEmailResponseDTO checkEmail(String email) {
        Optional<User> userOpt = userService.findByEmail(email);
        if (userOpt.isEmpty()) {
            return CheckEmailResponseDTO.builder().registered(false).emailVerified(false).build();
        }
        User user = userOpt.get();
        return CheckEmailResponseDTO.builder()
                .registered(true)
                .emailVerified(user.isEmailVerified())
                .build();
    }

    @Override
    @Transactional
    public void removeUnverifiedAccount(String email) {
        User user = userService.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("No existe una cuenta con ese email"));
        if (user.getStatus() != UserStatus.PENDING_VERIFICATION) {
            throw new IllegalStateException("Solo se puede eliminar una cuenta que aún no verificó el email");
        }
        userService.delete(user);
        log.info("Removed unverified account for email {}", LoggingUtils.maskEmail(email));
    }

    @Override
    @Transactional
    public AuthResponseDTO register(RegisterRequestDTO request) {
        Optional<User> existingOpt = userService.findByEmail(request.getEmail());
        if (existingOpt.isPresent()) {
            User existing = existingOpt.get();
            if (existing.getStatus() == UserStatus.PENDING_VERIFICATION) {
                userService.delete(existing);
                log.info("Replaced unverified user for email {}", LoggingUtils.maskEmail(request.getEmail()));
            } else {
                throw new IllegalArgumentException("El email ya está registrado y verificado. Iniciá sesión o usá otro email.");
            }
        }
        User user = userService.createUser(request.getEmail(), request.getPassword(), request.getName(), request.getCompany(), request.getPhone());
        log.info("REGISTER_SUCCESS userId={} email={}", user.getId(), LoggingUtils.maskEmail(user.getEmail()));
        String token = tokenProvider.generateToken(user.getId(), user.getEmail());
        String refreshToken = tokenProvider.generateRefreshToken(user.getId(), user.getEmail());
        refreshTokenService.issue(user.getId(), refreshToken);
        return AuthResponseDTO.builder().token(token).refreshToken(refreshToken).userId(user.getId()).email(user.getEmail()).name(user.getName()).emailVerified(false).superAdmin(false).verificationToken(user.getVerificationToken()).build();
    }

    @Override
    @Transactional
    public AuthResponseDTO login(LoginRequestDTO request) {
        Optional<User> userOpt = userService.validateCredentials(request.getEmail(), request.getPassword());
        if (userOpt.isEmpty()) {
            log.warn("LOGIN_FAILED email={}", LoggingUtils.maskEmail(request.getEmail()));
            throw new UnauthorizedException("Credenciales inválidas");
        }
        User user = userOpt.get();
        userService.updateLastLogin(user.getId());
        auditClient.record(user.getId(), "login", null, null, null);
        log.info("LOGIN_SUCCESS userId={} email={}", user.getId(), LoggingUtils.maskEmail(user.getEmail()));
        String token = tokenProvider.generateToken(user.getId(), user.getEmail(), user.isSuperAdmin());
        String refreshToken = tokenProvider.generateRefreshToken(user.getId(), user.getEmail());
        refreshTokenService.issue(user.getId(), refreshToken);
        return AuthResponseDTO.builder().token(token).refreshToken(refreshToken).userId(user.getId()).email(user.getEmail()).name(user.getName()).emailVerified(user.isEmailVerified()).superAdmin(user.isSuperAdmin()).build();
    }

    @Override
    public AuthResponseDTO getCurrentUser(String token) {
        Long userId = tokenProvider.extractUserId(token);
        String email = tokenProvider.extractEmail(token);
        if (userId == null || email == null) {
            throw new UnauthorizedException("Token inv?lido");
        }
        Optional<User> userOpt = userService.findById(userId);
        if (userOpt.isEmpty()) {
            throw new UnauthorizedException("Usuario no encontrado");
        }
        User user = userOpt.get();
        if (!tokenProvider.validateToken(token, user.getEmail())) {
            throw new UnauthorizedException("Token inv?lido o expirado");
        }
        return AuthResponseDTO.builder().userId(user.getId()).email(user.getEmail()).name(user.getName()).emailVerified(user.isEmailVerified()).superAdmin(user.isSuperAdmin()).build();
    }

    @Override
    @Transactional
    public AuthResponseDTO refreshToken(RefreshTokenRequestDTO request) {
        String refreshToken = request.getRefreshToken();
        String email = tokenProvider.extractEmail(refreshToken);
        Long userId = tokenProvider.extractUserId(refreshToken);
        if (email == null || userId == null) {
            throw new UnauthorizedException("Refresh token inv?lido");
        }
        Optional<User> userOpt = userService.findById(userId);
        if (userOpt.isEmpty() || !tokenProvider.validateRefreshToken(refreshToken, userOpt.get().getEmail())) {
            throw new UnauthorizedException("Refresh token inv?lido o expirado");
        }
        // Defense in depth: ademas del JWT, validar que el refresh este persistido y NO revocado.
        if (!refreshTokenService.isValid(refreshToken)) {
            log.warn("REFRESH_TOKEN_REVOKED_OR_UNKNOWN userId={} email={}", userId, LoggingUtils.maskEmail(email));
            throw new UnauthorizedException("Refresh token revocado o invalido");
        }
        User user = userOpt.get();
        String newToken = tokenProvider.generateToken(user.getId(), user.getEmail(), user.isSuperAdmin());
        String newRefreshToken = tokenProvider.generateRefreshToken(user.getId(), user.getEmail());
        // Rotation: revoca el viejo, persiste el nuevo. Si el atacante usa el viejo despues, falla.
        refreshTokenService.rotate(user.getId(), refreshToken, newRefreshToken);
        return AuthResponseDTO.builder().token(newToken).refreshToken(newRefreshToken).userId(user.getId()).email(user.getEmail()).name(user.getName()).emailVerified(user.isEmailVerified()).superAdmin(user.isSuperAdmin()).build();
    }

    /** Logout puntual: revoca el refresh token enviado. */
    @Override
    @Transactional
    public void logout(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) return;
        refreshTokenService.revoke(refreshToken);
    }

    /** Logout-all: revoca todos los refresh tokens del usuario. */
    @Override
    @Transactional
    public int logoutAll(Long userId) {
        if (userId == null) return 0;
        return refreshTokenService.revokeAllForUser(userId);
    }

    @Override
    @Transactional
    public void verifyEmail(String token) {
        Optional<User> userOpt = userService.findByVerificationToken(token);
        if (userOpt.isEmpty()) {
            throw new IllegalArgumentException("Token de verificaci?n inv?lido o expirado");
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
        String verificationUrl = verificationBaseUrl.trim().replaceAll("/$", "") + "/api/auth/verify-email?token=" + user.getVerificationToken();
        if (notificationClient.isConfigured()) {
            notificationClient.sendVerificationEmail(user.getEmail(), user.getName(), verificationUrl);
        }
        log.info("Token de verificaci?n regenerado y email enviado para: {}", email);
    }

    @Override
    @Transactional
    public void forgotPassword(ForgotPasswordRequestDTO request) {
        Optional<User> userOpt = userService.findByEmail(request.getEmail());
        if (userOpt.isEmpty()) {
            log.debug("FORGOT_PASSWORD: email no registrado (no se revela)");
            return;
        }
        User user = userOpt.get();
        String token = UUID.randomUUID().toString();
        Instant expiresAt = Instant.now().plusSeconds(PASSWORD_RESET_EXPIRATION_HOURS * 3600L);
        PasswordResetToken resetToken = PasswordResetToken.builder()
                .userId(user.getId())
                .token(token)
                .expiresAt(expiresAt)
                .build();
        passwordResetTokenRepository.save(resetToken);
        String resetUrl = frontendBaseUrl.replaceAll("/$", "") + "/reset-password?token=" + token;
        if (notificationClient.isConfigured()) {
            notificationClient.sendPasswordResetEmail(user.getEmail(), user.getName(), resetUrl);
        }
        log.info("FORGOT_PASSWORD: token generado para userId={} email={}", user.getId(), user.getEmail());
    }

    @Override
    @Transactional
    public void resetPassword(ResetPasswordRequestDTO request) {
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new IllegalArgumentException("Las contrase?as no coinciden");
        }
        Optional<PasswordResetToken> tokenOpt = passwordResetTokenRepository.findByToken(request.getToken().trim());
        if (tokenOpt.isEmpty()) {
            throw new IllegalArgumentException("Token de restablecimiento inv?lido o expirado");
        }
        PasswordResetToken resetToken = tokenOpt.get();
        if (resetToken.isUsed()) {
            throw new IllegalArgumentException("Este enlace ya fue utilizado");
        }
        if (resetToken.isExpired()) {
            throw new IllegalArgumentException("El enlace ha expirado. Solicit? uno nuevo.");
        }
        userService.updatePassword(resetToken.getUserId(), request.getNewPassword());
        resetToken.setUsedAt(Instant.now());
        passwordResetTokenRepository.save(resetToken);
        int revoked = refreshTokenService.revokeAllForUser(resetToken.getUserId());
        log.info("RESET_PASSWORD: contrasena actualizada para userId={} refreshTokensRevoked={}", resetToken.getUserId(), revoked);
    }

    @Override
    @Transactional
    public void changePassword(Long userId, ChangePasswordRequestDTO request) {
        User user = userService.findById(userId)
                .orElseThrow(() -> new UnauthorizedException("Usuario no encontrado"));
        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPasswordHash())) {
            log.warn("CHANGE_PASSWORD_FAILED: contrase?a actual incorrecta userId={}", userId);
            throw new UnauthorizedException("La contrase?a actual es incorrecta");
        }
        userService.updatePassword(userId, request.getNewPassword());
        // Best practice: invalidar TODAS las sesiones tras cambiar password.
        int revoked = refreshTokenService.revokeAllForUser(userId);
        log.info("CHANGE_PASSWORD_SUCCESS userId={} refreshTokensRevoked={}", userId, revoked);
    }

    /**
     * Tambien revocamos refresh tokens cuando el usuario hace reset-password
     * (ya autenticado o no — el flujo de reset implica que algo fallo).
     */
}