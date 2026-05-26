package com.tomirapaccioni.botplatform.identity.controller;

import com.tomirapaccioni.botplatform.identity.application.dto.*;
import com.tomirapaccioni.botplatform.identity.application.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping({"/api/auth", "/api/v1/auth"})
@RequiredArgsConstructor
@Tag(name = "Autenticación", description = "Identity service - registro, login, JWT")
public class AuthController {

    private final AuthService authService;

    @GetMapping("/check-email")
    @Operation(summary = "Consultar si un email está registrado y si ya verificó")
    public ResponseEntity<CheckEmailResponseDTO> checkEmail(@RequestParam String email) {
        CheckEmailResponseDTO response = authService.checkEmail(email);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/remove-unverified")
    @Operation(summary = "Eliminar cuenta no verificada (para poder volver a registrarse con el mismo email)")
    public ResponseEntity<Map<String, String>> removeUnverified(@Valid @RequestBody EmailRequestDTO request) {
        authService.removeUnverifiedAccount(request.getEmail());
        return ResponseEntity.ok(Map.of("status", "ok", "message", "Cuenta no verificada eliminada. Podés registrarte de nuevo."));
    }

    @PostMapping("/register")
    @Operation(summary = "Registrar nuevo usuario")
    public ResponseEntity<AuthResponseDTO> register(@Valid @RequestBody RegisterRequestDTO request) {
        AuthResponseDTO response = authService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/login")
    @Operation(summary = "Iniciar sesión")
    public ResponseEntity<AuthResponseDTO> login(@Valid @RequestBody LoginRequestDTO request) {
        AuthResponseDTO response = authService.login(request);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/me")
    @Operation(summary = "Usuario actual (requiere Bearer token)")
    public ResponseEntity<AuthResponseDTO> getCurrentUser(@RequestHeader("Authorization") String authHeader) {
        String token = authHeader.replace("Bearer ", "").trim();
        AuthResponseDTO response = authService.getCurrentUser(token);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/refresh")
    @Operation(summary = "Refrescar token de acceso")
    public ResponseEntity<AuthResponseDTO> refresh(@Valid @RequestBody RefreshTokenRequestDTO request) {
        AuthResponseDTO response = authService.refreshToken(request);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/verify-email")
    @Operation(summary = "Verificar email con token")
    public ResponseEntity<Map<String, String>> verifyEmail(@RequestParam String token) {
        authService.verifyEmail(token);
        return ResponseEntity.ok(Map.of("status", "success", "message", "Email verificado exitosamente"));
    }

    @PostMapping("/resend-verification")
    @Operation(summary = "Reenviar email de verificación (regenera token)")
    public ResponseEntity<Map<String, String>> resendVerification(@RequestParam String email) {
        authService.resendVerificationEmail(email);
        return ResponseEntity.ok(Map.of("status", "success", "message", "Email de verificación reenviado"));
    }

    @PostMapping("/forgot-password")
    @Operation(summary = "Solicitar restablecimiento de contraseña (envía email si el usuario existe)")
    public ResponseEntity<Map<String, String>> forgotPassword(@Valid @RequestBody ForgotPasswordRequestDTO request) {
        authService.forgotPassword(request);
        return ResponseEntity.ok(Map.of("message", "Si el email está registrado, recibirás un enlace para restablecer tu contraseña."));
    }

    @PostMapping("/reset-password")
    @Operation(summary = "Restablecer contraseña con el token del email")
    public ResponseEntity<Map<String, String>> resetPassword(@Valid @RequestBody ResetPasswordRequestDTO request) {
        authService.resetPassword(request);
        return ResponseEntity.ok(Map.of("status", "success", "message", "Contraseña actualizada correctamente"));
    }

    @PostMapping("/change-password")
    @Operation(summary = "Cambiar contraseña (requiere Bearer token)")
    public ResponseEntity<Map<String, String>> changePassword(@Valid @RequestBody ChangePasswordRequestDTO request, Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof Long)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        Long userId = (Long) authentication.getPrincipal();
        authService.changePassword(userId, request);
        return ResponseEntity.ok(Map.of("status", "success", "message", "Contraseña actualizada correctamente"));
    }

    @PostMapping("/logout")
    @Operation(summary = "Cierra sesion revocando el refresh token enviado")
    public ResponseEntity<Map<String, String>> logout(@Valid @RequestBody RefreshTokenRequestDTO request) {
        authService.logout(request.getRefreshToken());
        return ResponseEntity.ok(Map.of("status", "success", "message", "Sesion cerrada"));
    }

    @PostMapping("/logout-all")
    @Operation(summary = "Revoca TODAS las sesiones del usuario actual (requiere Bearer token)")
    public ResponseEntity<Map<String, Object>> logoutAll(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof Long)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        Long userId = (Long) authentication.getPrincipal();
        int revoked = authService.logoutAll(userId);
        return ResponseEntity.ok(Map.of("status", "success", "revokedTokens", revoked));
    }
}
