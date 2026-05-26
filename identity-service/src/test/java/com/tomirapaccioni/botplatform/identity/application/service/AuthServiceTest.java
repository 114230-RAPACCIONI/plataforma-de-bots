package com.tomirapaccioni.botplatform.identity.application.service;

import com.tomirapaccioni.botplatform.identity.application.dto.*;
import com.tomirapaccioni.botplatform.identity.application.exception.UnauthorizedException;
import com.tomirapaccioni.botplatform.identity.application.port.TokenProvider;
import com.tomirapaccioni.botplatform.identity.application.service.impl.AuthServiceImpl;
import com.tomirapaccioni.botplatform.identity.domain.PasswordResetToken;
import com.tomirapaccioni.botplatform.identity.domain.User;
import com.tomirapaccioni.botplatform.identity.domain.UserStatus;
import com.tomirapaccioni.botplatform.identity.infrastructure.integration.AuditClient;
import com.tomirapaccioni.botplatform.identity.infrastructure.integration.NotificationServiceClient;
import com.tomirapaccioni.botplatform.identity.infrastructure.persistence.PasswordResetTokenRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserService userService;
    @Mock
    private TokenProvider tokenProvider;
    @Mock
    private PasswordResetTokenRepository passwordResetTokenRepository;
    @Mock
    private NotificationServiceClient notificationClient;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private AuditClient auditClient;
    @Mock
    private com.tomirapaccioni.botplatform.identity.application.service.RefreshTokenService refreshTokenService;

    @InjectMocks
    private AuthServiceImpl authService;

    private static final String TOKEN = "jwt-token";
    private static final String REFRESH_TOKEN = "refresh-token";
    private static final Long USER_ID = 1L;
    private static final String EMAIL = "user@test.com";
    private static final String NAME = "Test User";

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(authService, "frontendBaseUrl", "http://localhost:4200");
        ReflectionTestUtils.setField(authService, "verificationBaseUrl", "http://localhost:8080");
    }

    @Test
    void register_whenEmailExistsAndVerified_throwsIllegalArgumentException() {
        RegisterRequestDTO request = new RegisterRequestDTO();
        request.setEmail(EMAIL);
        request.setPassword("password");
        request.setName(NAME);

        User existingActive = User.builder().id(99L).email(EMAIL).status(UserStatus.ACTIVE).build();
        when(userService.findByEmail(EMAIL)).thenReturn(Optional.of(existingActive));

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("registrado");
        verify(userService, never()).delete(any());
        verify(userService, never()).createUser(any(), any(), any(), any(), any());
    }

    @Test
    void register_whenEmailExistsButUnverified_replacesAndCreatesUser() {
        RegisterRequestDTO request = new RegisterRequestDTO();
        request.setEmail(EMAIL);
        request.setPassword("password");
        request.setName(NAME);
        request.setCompany("Company");
        request.setPhone("123");

        User existingUnverified = User.builder().id(99L).email(EMAIL).status(UserStatus.PENDING_VERIFICATION).build();
        User newUser = User.builder()
                .id(USER_ID)
                .email(EMAIL)
                .name(NAME)
                .verificationToken("vt-123")
                .build();

        when(userService.findByEmail(EMAIL)).thenReturn(Optional.of(existingUnverified));
        when(userService.createUser(eq(EMAIL), eq("password"), eq(NAME), eq("Company"), eq("123"))).thenReturn(newUser);
        when(tokenProvider.generateToken(USER_ID, EMAIL)).thenReturn(TOKEN);
        when(tokenProvider.generateRefreshToken(USER_ID, EMAIL)).thenReturn(REFRESH_TOKEN);

        AuthResponseDTO response = authService.register(request);

        verify(userService).delete(existingUnverified);
        verify(userService).createUser(eq(EMAIL), eq("password"), eq(NAME), eq("Company"), eq("123"));
        assertThat(response.getToken()).isEqualTo(TOKEN);
        assertThat(response.getEmail()).isEqualTo(EMAIL);
    }

    @Test
    void checkEmail_whenNotRegistered_returnsNotRegistered() {
        when(userService.findByEmail(EMAIL)).thenReturn(Optional.empty());

        CheckEmailResponseDTO result = authService.checkEmail(EMAIL);

        assertThat(result.isRegistered()).isFalse();
        assertThat(result.isEmailVerified()).isFalse();
    }

    @Test
    void checkEmail_whenRegisteredAndVerified_returnsVerified() {
        User user = User.builder().email(EMAIL).status(UserStatus.ACTIVE).build();
        when(userService.findByEmail(EMAIL)).thenReturn(Optional.of(user));

        CheckEmailResponseDTO result = authService.checkEmail(EMAIL);

        assertThat(result.isRegistered()).isTrue();
        assertThat(result.isEmailVerified()).isTrue();
    }

    @Test
    void checkEmail_whenRegisteredButUnverified_returnsUnverified() {
        User user = User.builder().email(EMAIL).status(UserStatus.PENDING_VERIFICATION).build();
        when(userService.findByEmail(EMAIL)).thenReturn(Optional.of(user));

        CheckEmailResponseDTO result = authService.checkEmail(EMAIL);

        assertThat(result.isRegistered()).isTrue();
        assertThat(result.isEmailVerified()).isFalse();
    }

    @Test
    void removeUnverifiedAccount_whenUnverified_deletesUser() {
        User user = User.builder().id(99L).email(EMAIL).status(UserStatus.PENDING_VERIFICATION).build();
        when(userService.findByEmail(EMAIL)).thenReturn(Optional.of(user));

        authService.removeUnverifiedAccount(EMAIL);

        verify(userService).delete(user);
    }

    @Test
    void removeUnverifiedAccount_whenVerified_throws() {
        User user = User.builder().id(99L).email(EMAIL).status(UserStatus.ACTIVE).build();
        when(userService.findByEmail(EMAIL)).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.removeUnverifiedAccount(EMAIL))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("no verificó");
        verify(userService, never()).delete(any());
    }

    @Test
    void removeUnverifiedAccount_whenEmailNotFound_throws() {
        when(userService.findByEmail(EMAIL)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.removeUnverifiedAccount(EMAIL))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("No existe");
        verify(userService, never()).delete(any());
    }

    @Test
    void register_whenEmailNotExists_createsUserAndReturnsTokens() {
        RegisterRequestDTO request = new RegisterRequestDTO();
        request.setEmail(EMAIL);
        request.setPassword("password");
        request.setName(NAME);
        request.setCompany("Company");
        request.setPhone("123");

        User user = User.builder()
                .id(USER_ID)
                .email(EMAIL)
                .name(NAME)
                .verificationToken("vt-123")
                .build();

        when(userService.findByEmail(EMAIL)).thenReturn(Optional.empty());
        when(userService.createUser(eq(EMAIL), eq("password"), eq(NAME), eq("Company"), eq("123"))).thenReturn(user);
        when(tokenProvider.generateToken(USER_ID, EMAIL)).thenReturn(TOKEN);
        when(tokenProvider.generateRefreshToken(USER_ID, EMAIL)).thenReturn(REFRESH_TOKEN);

        AuthResponseDTO response = authService.register(request);

        assertThat(response.getToken()).isEqualTo(TOKEN);
        assertThat(response.getSuperAdmin()).isFalse();
        assertThat(response.getRefreshToken()).isEqualTo(REFRESH_TOKEN);
        assertThat(response.getUserId()).isEqualTo(USER_ID);
        assertThat(response.getEmail()).isEqualTo(EMAIL);
        assertThat(response.getName()).isEqualTo(NAME);
        assertThat(response.getEmailVerified()).isFalse();
        assertThat(response.getVerificationToken()).isEqualTo("vt-123");
    }

    @Test
    void login_whenInvalidCredentials_throwsUnauthorizedException() {
        LoginRequestDTO request = new LoginRequestDTO();
        request.setEmail(EMAIL);
        request.setPassword("wrong");

        when(userService.validateCredentials(EMAIL, "wrong")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("Credenciales");
        verify(userService, never()).updateLastLogin(any());
    }

    @Test
    void login_whenValidCredentials_returnsTokensAndRecordsAudit() {
        LoginRequestDTO request = new LoginRequestDTO();
        request.setEmail(EMAIL);
        request.setPassword("password");

        User user = User.builder().id(USER_ID).email(EMAIL).name(NAME).build();

        when(userService.validateCredentials(EMAIL, "password")).thenReturn(Optional.of(user));
        when(tokenProvider.generateToken(eq(USER_ID), eq(EMAIL), anyBoolean())).thenReturn(TOKEN);
        when(tokenProvider.generateRefreshToken(USER_ID, EMAIL)).thenReturn(REFRESH_TOKEN);

        AuthResponseDTO response = authService.login(request);

        assertThat(response.getToken()).isEqualTo(TOKEN);
        assertThat(response.getUserId()).isEqualTo(USER_ID);
        assertThat(response.getSuperAdmin()).isFalse();
        verify(userService).updateLastLogin(USER_ID);
        verify(auditClient).record(eq(USER_ID), eq("login"), any(), any(), any());
    }

    @Test
    void login_whenUserIsSuperAdmin_returnsSuperAdminTrue() {
        User superAdminUser = User.builder().id(USER_ID).email(EMAIL).name(NAME).superAdmin(true).build();
        LoginRequestDTO request = new LoginRequestDTO();
        request.setEmail(EMAIL);
        request.setPassword("password");
        when(userService.validateCredentials(EMAIL, "password")).thenReturn(Optional.of(superAdminUser));
        when(tokenProvider.generateToken(eq(USER_ID), eq(EMAIL), eq(true))).thenReturn(TOKEN);
        when(tokenProvider.generateRefreshToken(USER_ID, EMAIL)).thenReturn(REFRESH_TOKEN);

        AuthResponseDTO response = authService.login(request);

        assertThat(response.getSuperAdmin()).isTrue();
        verify(tokenProvider).generateToken(USER_ID, EMAIL, true);
    }

    @Test
    void getCurrentUser_whenTokenInvalid_throwsUnauthorizedException() {
        when(tokenProvider.extractUserId(TOKEN)).thenReturn(null);

        assertThatThrownBy(() -> authService.getCurrentUser(TOKEN))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void getCurrentUser_whenUserNotFound_throwsUnauthorizedException() {
        when(tokenProvider.extractUserId(TOKEN)).thenReturn(USER_ID);
        when(tokenProvider.extractEmail(TOKEN)).thenReturn(EMAIL);
        when(userService.findById(USER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.getCurrentUser(TOKEN))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("Usuario no encontrado");
    }

    @Test
    void getCurrentUser_whenTokenInvalidForUser_throwsUnauthorizedException() {
        User user = User.builder().id(USER_ID).email(EMAIL).build();
        when(tokenProvider.extractUserId(TOKEN)).thenReturn(USER_ID);
        when(tokenProvider.extractEmail(TOKEN)).thenReturn(EMAIL);
        when(userService.findById(USER_ID)).thenReturn(Optional.of(user));
        when(tokenProvider.validateToken(TOKEN, EMAIL)).thenReturn(false);

        assertThatThrownBy(() -> authService.getCurrentUser(TOKEN))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("Token");
    }

    @Test
    void getCurrentUser_whenValid_returnsUserData() {
        User user = User.builder().id(USER_ID).email(EMAIL).name(NAME).build();
        when(tokenProvider.extractUserId(TOKEN)).thenReturn(USER_ID);
        when(tokenProvider.extractEmail(TOKEN)).thenReturn(EMAIL);
        when(userService.findById(USER_ID)).thenReturn(Optional.of(user));
        when(tokenProvider.validateToken(TOKEN, EMAIL)).thenReturn(true);

        AuthResponseDTO response = authService.getCurrentUser(TOKEN);

        assertThat(response.getUserId()).isEqualTo(USER_ID);
        assertThat(response.getEmail()).isEqualTo(EMAIL);
        assertThat(response.getName()).isEqualTo(NAME);
    }

    @Test
    void refreshToken_whenInvalid_throwsUnauthorizedException() {
        RefreshTokenRequestDTO request = new RefreshTokenRequestDTO();
        request.setRefreshToken(REFRESH_TOKEN);
        when(tokenProvider.extractEmail(REFRESH_TOKEN)).thenReturn(null);

        assertThatThrownBy(() -> authService.refreshToken(request))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void refreshToken_whenValid_returnsNewTokens() {
        RefreshTokenRequestDTO request = new RefreshTokenRequestDTO();
        request.setRefreshToken(REFRESH_TOKEN);
        User user = User.builder().id(USER_ID).email(EMAIL).name(NAME).build();

        when(tokenProvider.extractEmail(REFRESH_TOKEN)).thenReturn(EMAIL);
        when(tokenProvider.extractUserId(REFRESH_TOKEN)).thenReturn(USER_ID);
        when(userService.findById(USER_ID)).thenReturn(Optional.of(user));
        when(tokenProvider.validateRefreshToken(REFRESH_TOKEN, EMAIL)).thenReturn(true);
        when(refreshTokenService.isValid(REFRESH_TOKEN)).thenReturn(true);
        when(tokenProvider.generateToken(eq(USER_ID), eq(EMAIL), anyBoolean())).thenReturn("new-token");
        when(tokenProvider.generateRefreshToken(USER_ID, EMAIL)).thenReturn("new-refresh");

        AuthResponseDTO response = authService.refreshToken(request);

        assertThat(response.getToken()).isEqualTo("new-token");
        assertThat(response.getRefreshToken()).isEqualTo("new-refresh");
        verify(refreshTokenService).rotate(USER_ID, REFRESH_TOKEN, "new-refresh");
    }

    @Test
    void verifyEmail_whenTokenInvalid_throwsIllegalArgumentException() {
        when(userService.findByVerificationToken("bad-token")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.verifyEmail("bad-token"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Token");
    }

    @Test
    void verifyEmail_whenAlreadyVerified_throwsIllegalArgumentException() {
        User user = User.builder().status(UserStatus.ACTIVE).build();
        when(userService.findByVerificationToken("token")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.verifyEmail("token"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ya fue verificado");
    }

    @Test
    void verifyEmail_whenValid_updatesUserStatus() {
        User user = User.builder().id(USER_ID).status(UserStatus.PENDING_VERIFICATION).verificationToken("vt").build();
        when(userService.findByVerificationToken("vt")).thenReturn(Optional.of(user));

        authService.verifyEmail("vt");

        assertThat(user.getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(user.getVerificationToken()).isNull();
        verify(userService).save(user);
    }

    @Test
    void resendVerificationEmail_whenUserNotFound_throwsIllegalArgumentException() {
        when(userService.findByEmail(EMAIL)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.resendVerificationEmail(EMAIL))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("No existe");
    }

    @Test
    void resendVerificationEmail_whenAlreadyVerified_throwsIllegalArgumentException() {
        User user = User.builder().status(UserStatus.ACTIVE).build();
        when(userService.findByEmail(EMAIL)).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.resendVerificationEmail(EMAIL))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ya fue verificado");
    }

    @Test
    void resendVerificationEmail_whenValid_regeneratesTokenAndSendsEmail() {
        User user = User.builder().id(USER_ID).email(EMAIL).name(NAME).status(UserStatus.PENDING_VERIFICATION).build();
        when(userService.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(notificationClient.isConfigured()).thenReturn(true);

        authService.resendVerificationEmail(EMAIL);

        verify(userService).save(any(User.class));
        verify(notificationClient).sendVerificationEmail(eq(EMAIL), eq(NAME), any());
    }

    @Test
    void resendVerificationEmail_whenNotificationNotConfigured_savesUserWithoutSending() {
        User user = User.builder().id(USER_ID).email(EMAIL).name(NAME).status(UserStatus.PENDING_VERIFICATION).build();
        when(userService.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(notificationClient.isConfigured()).thenReturn(false);

        authService.resendVerificationEmail(EMAIL);

        verify(userService).save(any(User.class));
        verify(notificationClient, never()).sendVerificationEmail(any(), any(), any());
    }

    @Test
    void forgotPassword_whenUserNotFound_doesNothing() {
        ForgotPasswordRequestDTO request = new ForgotPasswordRequestDTO();
        request.setEmail("unknown@test.com");
        when(userService.findByEmail("unknown@test.com")).thenReturn(Optional.empty());

        authService.forgotPassword(request);

        verify(passwordResetTokenRepository, never()).save(any());
        verify(notificationClient, never()).sendPasswordResetEmail(any(), any(), any());
    }

    @Test
    void forgotPassword_whenUserExists_andNotificationConfigured_sendsEmail() {
        ForgotPasswordRequestDTO request = new ForgotPasswordRequestDTO();
        request.setEmail(EMAIL);
        User user = User.builder().id(USER_ID).email(EMAIL).name(NAME).build();
        when(userService.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(notificationClient.isConfigured()).thenReturn(true);

        authService.forgotPassword(request);

        ArgumentCaptor<PasswordResetToken> tokenCaptor = ArgumentCaptor.forClass(PasswordResetToken.class);
        verify(passwordResetTokenRepository).save(tokenCaptor.capture());
        assertThat(tokenCaptor.getValue().getUserId()).isEqualTo(USER_ID);
        verify(notificationClient).sendPasswordResetEmail(eq(EMAIL), eq(NAME), any());
    }

    @Test
    void forgotPassword_whenUserExists_andNotificationNotConfigured_doesNotSendEmail() {
        ForgotPasswordRequestDTO request = new ForgotPasswordRequestDTO();
        request.setEmail(EMAIL);
        User user = User.builder().id(USER_ID).email(EMAIL).name(NAME).build();
        when(userService.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(notificationClient.isConfigured()).thenReturn(false);

        authService.forgotPassword(request);

        verify(passwordResetTokenRepository).save(any());
        verify(notificationClient, never()).sendPasswordResetEmail(any(), any(), any());
    }

    @Test
    void resetPassword_whenPasswordsDoNotMatch_throwsIllegalArgumentException() {
        ResetPasswordRequestDTO request = new ResetPasswordRequestDTO();
        request.setToken("token");
        request.setNewPassword("new");
        request.setConfirmPassword("different");

        assertThatThrownBy(() -> authService.resetPassword(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("no coinciden");
    }

    @Test
    void resetPassword_whenTokenInvalid_throwsIllegalArgumentException() {
        ResetPasswordRequestDTO request = new ResetPasswordRequestDTO();
        request.setToken("bad");
        request.setNewPassword("new");
        request.setConfirmPassword("new");
        when(passwordResetTokenRepository.findByToken("bad")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.resetPassword(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("restablecimiento");
    }

    @Test
    void resetPassword_whenTokenUsed_throwsIllegalArgumentException() {
        ResetPasswordRequestDTO request = new ResetPasswordRequestDTO();
        request.setToken("token");
        request.setNewPassword("new");
        request.setConfirmPassword("new");
        PasswordResetToken token = PasswordResetToken.builder().userId(USER_ID).usedAt(Instant.now()).build();
        when(passwordResetTokenRepository.findByToken("token")).thenReturn(Optional.of(token));

        assertThatThrownBy(() -> authService.resetPassword(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ya fue utilizado");
    }

    @Test
    void resetPassword_whenTokenExpired_throwsIllegalArgumentException() {
        ResetPasswordRequestDTO request = new ResetPasswordRequestDTO();
        request.setToken("token");
        request.setNewPassword("new");
        request.setConfirmPassword("new");
        PasswordResetToken resetToken = PasswordResetToken.builder()
                .userId(USER_ID)
                .token("token")
                .expiresAt(Instant.now().minusSeconds(3600))
                .build();
        when(passwordResetTokenRepository.findByToken("token")).thenReturn(Optional.of(resetToken));

        assertThatThrownBy(() -> authService.resetPassword(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("expirado");
    }

    @Test
    void resetPassword_whenValid_updatesPassword() {
        ResetPasswordRequestDTO request = new ResetPasswordRequestDTO();
        request.setToken("token");
        request.setNewPassword("new");
        request.setConfirmPassword("new");
        PasswordResetToken resetToken = PasswordResetToken.builder()
                .userId(USER_ID)
                .expiresAt(Instant.now().plusSeconds(3600))
                .build();
        when(passwordResetTokenRepository.findByToken("token")).thenReturn(Optional.of(resetToken));

        authService.resetPassword(request);

        verify(userService).updatePassword(USER_ID, "new");
        verify(passwordResetTokenRepository).save(resetToken);
    }

    @Test
    void changePassword_whenUserNotFound_throwsUnauthorizedException() {
        ChangePasswordRequestDTO request = new ChangePasswordRequestDTO();
        request.setCurrentPassword("old");
        request.setNewPassword("new");
        when(userService.findById(USER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.changePassword(USER_ID, request))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void changePassword_whenCurrentPasswordWrong_throwsUnauthorizedException() {
        ChangePasswordRequestDTO request = new ChangePasswordRequestDTO();
        request.setCurrentPassword("wrong");
        request.setNewPassword("new");
        User user = User.builder().id(USER_ID).passwordHash("hash").build();
        when(userService.findById(USER_ID)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong", "hash")).thenReturn(false);

        assertThatThrownBy(() -> authService.changePassword(USER_ID, request))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("incorrecta");
    }

    @Test
    void changePassword_whenValid_updatesPassword() {
        ChangePasswordRequestDTO request = new ChangePasswordRequestDTO();
        request.setCurrentPassword("old");
        request.setNewPassword("new");
        User user = User.builder().id(USER_ID).passwordHash("hash").build();
        when(userService.findById(USER_ID)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("old", "hash")).thenReturn(true);

        authService.changePassword(USER_ID, request);

        verify(userService).updatePassword(USER_ID, "new");
    }
}
