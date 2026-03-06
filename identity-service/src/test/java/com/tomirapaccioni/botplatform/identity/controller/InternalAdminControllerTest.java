package com.tomirapaccioni.botplatform.identity.controller;

import com.tomirapaccioni.botplatform.identity.application.dto.admin.AdminOrganizationDetailDTO;
import com.tomirapaccioni.botplatform.identity.application.dto.admin.AdminOrganizationSummaryDTO;
import com.tomirapaccioni.botplatform.identity.application.dto.admin.AdminUserDetailDTO;
import com.tomirapaccioni.botplatform.identity.application.dto.admin.AdminUserSummaryDTO;
import com.tomirapaccioni.botplatform.identity.application.service.AdminCommandService;
import com.tomirapaccioni.botplatform.identity.application.service.AdminQueryService;
import com.tomirapaccioni.botplatform.identity.config.InternalKeyValidator;
import com.tomirapaccioni.botplatform.identity.domain.UserStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InternalAdminControllerTest {

    @Mock
    private AdminQueryService adminQueryService;
    @Mock
    private AdminCommandService adminCommandService;
    @Mock
    private InternalKeyValidator internalKeyValidator;

    private InternalAdminController controller;

    @BeforeEach
    void setUp() {
        controller = new InternalAdminController(adminQueryService, adminCommandService, internalKeyValidator);
    }

    @Test
    void listUsers_whenInvalidKey_returns401() {
        when(internalKeyValidator.isValid("bad")).thenReturn(false);

        ResponseEntity<?> resp = controller.listUsers(0, 20, null, null, "bad");

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        verify(adminQueryService, org.mockito.Mockito.never()).listUsers(any(), any(), any());
    }

    @Test
    void listUsers_whenValidKey_returnsPage() {
        when(internalKeyValidator.isValid("key")).thenReturn(true);
        Page<AdminUserSummaryDTO> page = new PageImpl<>(List.of(
                AdminUserSummaryDTO.builder().id(1L).email("a@test.com").name("A").status(UserStatus.ACTIVE.name()).superAdmin(false).build()
        ), PageRequest.of(0, 20), 1);
        when(adminQueryService.listUsers(any(), eq(null), eq(null))).thenReturn(page);

        ResponseEntity<?> resp = controller.listUsers(0, 20, null, null, "key");

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(resp.getBody()).isNotNull();
        assertThat(resp.getBody()).isInstanceOf(PageImpl.class);
    }

    @Test
    void getUserDetail_whenInvalidKey_returns401() {
        when(internalKeyValidator.isValid("bad")).thenReturn(false);

        ResponseEntity<?> resp = controller.getUserDetail(1L, "bad");

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void getUserDetail_whenValidKeyAndUserExists_returnsDetail() {
        when(internalKeyValidator.isValid("key")).thenReturn(true);
        AdminUserDetailDTO dto = AdminUserDetailDTO.builder().id(1L).email("u@test.com").name("U").build();
        when(adminQueryService.getUserDetail(1L)).thenReturn(Optional.of(dto));

        ResponseEntity<?> resp = controller.getUserDetail(1L, "key");

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(resp.getBody()).isEqualTo(dto);
    }

    @Test
    void getUserDetail_whenUserNotFound_returns404() {
        when(internalKeyValidator.isValid("key")).thenReturn(true);
        when(adminQueryService.getUserDetail(1L)).thenReturn(Optional.empty());

        ResponseEntity<?> resp = controller.getUserDetail(1L, "key");

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void listOrganizations_whenInvalidKey_returns401() {
        when(internalKeyValidator.isValid("bad")).thenReturn(false);

        ResponseEntity<?> resp = controller.listOrganizations(0, 20, "bad");

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void listOrganizations_whenValidKey_returnsPage() {
        when(internalKeyValidator.isValid("key")).thenReturn(true);
        Page<AdminOrganizationSummaryDTO> page = new PageImpl<>(List.of(
                AdminOrganizationSummaryDTO.builder().id(1L).name("Org").slug("org").ownerId(1L).build()
        ), PageRequest.of(0, 20), 1);
        when(adminQueryService.listOrganizations(any())).thenReturn(page);

        ResponseEntity<?> resp = controller.listOrganizations(0, 20, "key");

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(resp.getBody()).isNotNull();
    }

    @Test
    void getOrganizationDetail_whenNotFound_returns404() {
        when(internalKeyValidator.isValid("key")).thenReturn(true);
        when(adminQueryService.getOrganizationDetail(99L)).thenReturn(Optional.empty());

        ResponseEntity<?> resp = controller.getOrganizationDetail(99L, "key");

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void getOrganizationDetail_whenFound_returnsDetail() {
        when(internalKeyValidator.isValid("key")).thenReturn(true);
        AdminOrganizationDetailDTO dto = AdminOrganizationDetailDTO.builder().id(1L).name("N").slug("s").ownerId(1L).build();
        when(adminQueryService.getOrganizationDetail(1L)).thenReturn(Optional.of(dto));

        ResponseEntity<?> resp = controller.getOrganizationDetail(1L, "key");

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(resp.getBody()).isEqualTo(dto);
    }
}
