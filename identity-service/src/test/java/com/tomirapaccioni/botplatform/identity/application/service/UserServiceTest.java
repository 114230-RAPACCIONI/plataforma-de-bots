package com.tomirapaccioni.botplatform.identity.application.service;

import com.tomirapaccioni.botplatform.identity.domain.User;
import com.tomirapaccioni.botplatform.identity.domain.UserStatus;
import com.tomirapaccioni.botplatform.identity.infrastructure.persistence.UserRepository;
import com.tomirapaccioni.botplatform.identity.application.service.impl.UserServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UserServiceImpl userService;

    private static final Long USER_ID = 1L;
    private static final String EMAIL = "user@test.com";
    private static final String PASSWORD = "password123";
    private static final String HASH = "bcrypt-hash";

    @Test
    void emailExists_whenExists_returnsTrue() {
        when(userRepository.existsByEmail("user@test.com")).thenReturn(true);

        assertThat(userService.emailExists(EMAIL)).isTrue();
        verify(userRepository).existsByEmail("user@test.com");
    }

    @Test
    void emailExists_whenNotExists_returnsFalse() {
        when(userRepository.existsByEmail("user@test.com")).thenReturn(false);

        assertThat(userService.emailExists(EMAIL)).isFalse();
    }

    @Test
    void emailExists_normalizesEmailToLowerCase() {
        when(userRepository.existsByEmail("user@test.com")).thenReturn(false);

        userService.emailExists("USER@TEST.COM");

        verify(userRepository).existsByEmail("user@test.com");
    }

    @Test
    void createUser_whenEmailExists_throwsIllegalArgumentException() {
        when(userRepository.existsByEmail("user@test.com")).thenReturn(true);

        assertThatThrownBy(() -> userService.createUser(EMAIL, PASSWORD, "Name", null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ya está registrado");
        verify(userRepository, never()).save(any());
    }

    @Test
    void createUser_whenValid_createsUserWithPendingVerification() {
        when(userRepository.existsByEmail("user@test.com")).thenReturn(false);
        when(passwordEncoder.encode(PASSWORD)).thenReturn(HASH);

        User saved = User.builder()
                .id(USER_ID)
                .email(EMAIL)
                .passwordHash(HASH)
                .name("Name")
                .status(UserStatus.PENDING_VERIFICATION)
                .verificationToken("vt")
                .build();
        when(userRepository.save(any(User.class))).thenReturn(saved);

        User result = userService.createUser(EMAIL, PASSWORD, "Name", "Company", "123");

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User captured = captor.getValue();
        assertThat(captured.getEmail()).isEqualTo("user@test.com");
        assertThat(captured.getPasswordHash()).isEqualTo(HASH);
        assertThat(captured.getName()).isEqualTo("Name");
        assertThat(captured.getCompany()).isEqualTo("Company");
        assertThat(captured.getPhone()).isEqualTo("123");
        assertThat(captured.getStatus()).isEqualTo(UserStatus.PENDING_VERIFICATION);
        assertThat(captured.getVerificationToken()).isNotNull();
    }

    @Test
    void validateCredentials_whenUserNotFound_returnsEmpty() {
        when(userRepository.findByEmail("user@test.com")).thenReturn(Optional.empty());

        assertThat(userService.validateCredentials(EMAIL, PASSWORD)).isEmpty();
    }

    @Test
    void validateCredentials_whenPasswordWrong_returnsEmpty() {
        User user = User.builder().id(USER_ID).email(EMAIL).passwordHash(HASH).status(UserStatus.ACTIVE).build();
        when(userRepository.findByEmail("user@test.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(PASSWORD, HASH)).thenReturn(false);

        assertThat(userService.validateCredentials(EMAIL, PASSWORD)).isEmpty();
    }

    @Test
    void validateCredentials_whenUserInactive_returnsEmpty() {
        User user = User.builder().id(USER_ID).email(EMAIL).passwordHash(HASH).status(UserStatus.SUSPENDED).build();
        when(userRepository.findByEmail("user@test.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(PASSWORD, HASH)).thenReturn(true);

        assertThat(userService.validateCredentials(EMAIL, PASSWORD)).isEmpty();
    }

    @Test
    void validateCredentials_whenValid_returnsUser() {
        User user = User.builder().id(USER_ID).email(EMAIL).passwordHash(HASH).status(UserStatus.ACTIVE).build();
        when(userRepository.findByEmail("user@test.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(PASSWORD, HASH)).thenReturn(true);

        Optional<User> result = userService.validateCredentials(EMAIL, PASSWORD);

        assertThat(result).isPresent();
        assertThat(result.get().getId()).isEqualTo(USER_ID);
    }

    @Test
    void updateLastLogin_whenUserExists_updatesTimestamp() {
        User user = User.builder().id(USER_ID).build();
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));

        userService.updateLastLogin(USER_ID);

        verify(userRepository).save(user);
        assertThat(user.getLastLoginAt()).isNotNull();
    }

    @Test
    void updateLastLogin_whenUserNotExists_doesNothing() {
        when(userRepository.findById(USER_ID)).thenReturn(Optional.empty());

        userService.updateLastLogin(USER_ID);

        verify(userRepository, never()).save(any());
    }

    @Test
    void findById_delegatesToRepository() {
        User user = User.builder().id(USER_ID).build();
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));

        assertThat(userService.findById(USER_ID)).contains(user);
    }

    @Test
    void findByVerificationToken_delegatesToRepository() {
        User user = User.builder().verificationToken("vt").build();
        when(userRepository.findByVerificationToken("vt")).thenReturn(Optional.of(user));

        assertThat(userService.findByVerificationToken("vt")).contains(user);
    }

    @Test
    void findByEmail_delegatesToRepositoryWithNormalizedEmail() {
        User user = User.builder().email(EMAIL).build();
        when(userRepository.findByEmail("user@test.com")).thenReturn(Optional.of(user));

        assertThat(userService.findByEmail("USER@TEST.COM ")).contains(user);
        verify(userRepository).findByEmail("user@test.com");
    }

    @Test
    void save_delegatesToRepository() {
        User user = User.builder().id(USER_ID).build();
        when(userRepository.save(user)).thenReturn(user);

        User result = userService.save(user);

        assertThat(result).isEqualTo(user);
    }

    @Test
    void updatePassword_whenUserNotFound_throwsIllegalArgumentException() {
        when(userRepository.findById(USER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.updatePassword(USER_ID, "new"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("no encontrado");
    }

    @Test
    void updatePassword_whenValid_updatesHash() {
        User user = User.builder().id(USER_ID).passwordHash("old").build();
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));
        when(passwordEncoder.encode("new")).thenReturn("new-hash");

        userService.updatePassword(USER_ID, "new");

        assertThat(user.getPasswordHash()).isEqualTo("new-hash");
        verify(userRepository).save(user);
    }
}
