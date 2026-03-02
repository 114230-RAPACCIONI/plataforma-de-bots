package com.tomirapaccioni.botplatform.identity.controller;

import com.tomirapaccioni.botplatform.identity.application.dto.*;
import com.tomirapaccioni.botplatform.identity.application.exception.UnauthorizedException;
import com.tomirapaccioni.botplatform.identity.application.service.AuthService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    @Mock
    private AuthService authService;

    @InjectMocks
    private AuthController authController;

    @Test
    void register_whenValid_returns201() {
        RegisterRequestDTO request = new RegisterRequestDTO();
        request.setEmail("user@test.com");
        request.setPassword("password123");
        request.setName("User");
        AuthResponseDTO responseDTO = AuthResponseDTO.builder().userId(1L).token("jwt").build();
        when(authService.register(any())).thenReturn(responseDTO);

        ResponseEntity<AuthResponseDTO> response = authController.register(request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody().getUserId()).isEqualTo(1L);
    }

    @Test
    void login_whenValid_returns200() {
        LoginRequestDTO request = new LoginRequestDTO();
        request.setEmail("user@test.com");
        request.setPassword("password");
        AuthResponseDTO responseDTO = AuthResponseDTO.builder().userId(1L).build();
        when(authService.login(any())).thenReturn(responseDTO);

        ResponseEntity<AuthResponseDTO> response = authController.login(request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void getCurrentUser_extractsTokenFromHeader() {
        AuthResponseDTO responseDTO = AuthResponseDTO.builder().userId(1L).build();
        when(authService.getCurrentUser("jwt-token")).thenReturn(responseDTO);

        ResponseEntity<AuthResponseDTO> response = authController.getCurrentUser("Bearer jwt-token");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        verify(authService).getCurrentUser("jwt-token");
    }

    @Test
    void getCurrentUser_trimsBearerPrefix() {
        when(authService.getCurrentUser("token")).thenReturn(AuthResponseDTO.builder().build());

        authController.getCurrentUser("Bearer  token");

        verify(authService).getCurrentUser("token");
    }

    @Test
    void refresh_returnsNewTokens() {
        RefreshTokenRequestDTO request = new RefreshTokenRequestDTO();
        request.setRefreshToken("refresh");
        AuthResponseDTO responseDTO = AuthResponseDTO.builder().token("new").build();
        when(authService.refreshToken(any())).thenReturn(responseDTO);

        ResponseEntity<AuthResponseDTO> response = authController.refresh(request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void verifyEmail_returnsSuccess() {
        ResponseEntity<java.util.Map<String, String>> response = authController.verifyEmail("token");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsEntry("status", "success");
        verify(authService).verifyEmail("token");
    }

    @Test
    void resendVerification_returnsSuccess() {
        ResponseEntity<java.util.Map<String, String>> response = authController.resendVerification("user@test.com");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        verify(authService).resendVerificationEmail("user@test.com");
    }

    @Test
    void forgotPassword_returnsMessage() {
        ForgotPasswordRequestDTO request = new ForgotPasswordRequestDTO();
        request.setEmail("user@test.com");

        ResponseEntity<java.util.Map<String, String>> response = authController.forgotPassword(request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        verify(authService).forgotPassword(request);
    }

    @Test
    void resetPassword_returnsSuccess() {
        ResetPasswordRequestDTO request = new ResetPasswordRequestDTO();
        request.setToken("token");
        request.setNewPassword("newpass123");
        request.setConfirmPassword("newpass123");

        ResponseEntity<java.util.Map<String, String>> response = authController.resetPassword(request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        verify(authService).resetPassword(request);
    }

    @Test
    void changePassword_whenNotAuthenticated_returns401() {
        ChangePasswordRequestDTO request = new ChangePasswordRequestDTO();
        request.setCurrentPassword("old");
        request.setNewPassword("new");

        ResponseEntity<java.util.Map<String, String>> response = authController.changePassword(request, null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        verify(authService, never()).changePassword(any(), any());
    }

    @Test
    void changePassword_whenPrincipalNotLong_returns401() {
        ChangePasswordRequestDTO request = new ChangePasswordRequestDTO();
        request.setCurrentPassword("old");
        request.setNewPassword("new");
        Authentication auth = new UsernamePasswordAuthenticationToken("string-principal", null);

        ResponseEntity<java.util.Map<String, String>> response = authController.changePassword(request, auth);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void changePassword_whenAuthenticated_returnsSuccess() {
        ChangePasswordRequestDTO request = new ChangePasswordRequestDTO();
        request.setCurrentPassword("old");
        request.setNewPassword("new");
        Authentication auth = new UsernamePasswordAuthenticationToken(1L, null);

        ResponseEntity<java.util.Map<String, String>> response = authController.changePassword(request, auth);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        verify(authService).changePassword(1L, request);
    }
}
