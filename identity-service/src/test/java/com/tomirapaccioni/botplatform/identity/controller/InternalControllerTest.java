package com.tomirapaccioni.botplatform.identity.controller;

import com.tomirapaccioni.botplatform.identity.application.dto.OnUserRegisteredRequestDTO;
import com.tomirapaccioni.botplatform.identity.application.service.OrganizationService;
import com.tomirapaccioni.botplatform.identity.application.service.UserService;
import com.tomirapaccioni.botplatform.identity.domain.OrganizationRole;
import com.tomirapaccioni.botplatform.identity.domain.User;
import com.tomirapaccioni.botplatform.identity.infrastructure.integration.NotificationServiceClient;
import com.tomirapaccioni.botplatform.identity.infrastructure.integration.SubscriptionServiceClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InternalControllerTest {

    @Mock
    private UserService userService;
    @Mock
    private OrganizationService organizationService;
    @Mock
    private SubscriptionServiceClient subscriptionClient;
    @Mock
    private NotificationServiceClient notificationClient;
    @Mock
    private Environment environment;

    @InjectMocks
    private InternalController internalController;

    @BeforeEach
    void setUp() {
        org.springframework.test.util.ReflectionTestUtils.setField(internalController, "internalKey", "secret-key");
        org.springframework.test.util.ReflectionTestUtils.setField(internalController, "verificationBaseUrl", "http://localhost:8080");
        lenient().when(environment.getActiveProfiles()).thenReturn(new String[]{"test"});
    }

    @Test
    void getUserById_whenInvalidKey_returns401() {
        ResponseEntity<?> response = internalController.getUserById(1L, "wrong-key");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        verify(userService, never()).findById(any());
    }

    @Test
    void getUserById_whenValidKeyAndUserExists_returnsUser() {
        User user = User.builder().id(1L).email("u@test.com").name("User").build();
        when(userService.findById(1L)).thenReturn(Optional.of(user));

        ResponseEntity<?> response = internalController.getUserById(1L, "secret-key");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<?, ?> body = (Map<?, ?>) response.getBody();
        assertThat(body.get("email")).isEqualTo("u@test.com");
        assertThat(body.get("name")).isEqualTo("User");
    }

    @Test
    void getUserById_whenUserNotFound_returns404() {
        when(userService.findById(1L)).thenReturn(Optional.empty());

        ResponseEntity<?> response = internalController.getUserById(1L, "secret-key");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void checkMember_whenInvalidKey_returns401() {
        ResponseEntity<?> response = internalController.checkMember(1L, 10L, OrganizationRole.VIEWER, "wrong");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void onUserRegistered_whenPrincipalNotLong_returns401() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("string", null));
        OnUserRegisteredRequestDTO body = new OnUserRegisteredRequestDTO();
        body.setUserId(1L);
        body.setEmail("u@test.com");
        body.setName("User");
        body.setVerificationToken("vt");

        ResponseEntity<?> response = internalController.onUserRegistered(body);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        SecurityContextHolder.clearContext();
    }

    @Test
    void onUserRegistered_whenUserIdMismatch_returns403() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(1L, null));
        OnUserRegisteredRequestDTO body = new OnUserRegisteredRequestDTO();
        body.setUserId(2L);
        body.setEmail("u@test.com");
        body.setName("User");
        body.setVerificationToken("vt");

        ResponseEntity<?> response = internalController.onUserRegistered(body);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        SecurityContextHolder.clearContext();
    }

    @Test
    void onUserRegistered_whenValid_completesSuccessfully() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(1L, null));
        OnUserRegisteredRequestDTO body = new OnUserRegisteredRequestDTO();
        body.setUserId(1L);
        body.setEmail("u@test.com");
        body.setName("User");
        body.setVerificationToken("vt");
        when(subscriptionClient.isConfigured()).thenReturn(true);
        when(notificationClient.isConfigured()).thenReturn(true);

        ResponseEntity<?> response = internalController.onUserRegistered(body);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        verify(subscriptionClient).createInitialSubscription(1L);
        verify(notificationClient).sendVerificationEmail(eq("u@test.com"), eq("User"), any());
        SecurityContextHolder.clearContext();
    }

    @Test
    void checkMember_whenValidKeyAndHasRole_returns200() {
        com.tomirapaccioni.botplatform.identity.domain.OrganizationMember member =
                com.tomirapaccioni.botplatform.identity.domain.OrganizationMember.builder()
                        .role(OrganizationRole.ADMIN)
                        .build();
        when(organizationService.getMembership(1L, 10L)).thenReturn(Optional.of(member));

        ResponseEntity<?> response = internalController.checkMember(1L, 10L, OrganizationRole.VIEWER, "secret-key");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((Map<?, ?>) response.getBody()).get("role")).isEqualTo("ADMIN");
    }

    @Test
    void checkMember_whenInvalidRole_returns403() {
        when(organizationService.getMembership(1L, 10L)).thenReturn(Optional.empty());

        ResponseEntity<?> response = internalController.checkMember(1L, 10L, OrganizationRole.VIEWER, "secret-key");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void getUserById_whenUserHasNullEmail_returnsEmptyString() {
        User user = User.builder().id(1L).email(null).name("User").build();
        when(userService.findById(1L)).thenReturn(Optional.of(user));

        ResponseEntity<?> response = internalController.getUserById(1L, "secret-key");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<?, ?> body = (Map<?, ?>) response.getBody();
        assertThat(body.get("email")).isEqualTo("");
    }
}
