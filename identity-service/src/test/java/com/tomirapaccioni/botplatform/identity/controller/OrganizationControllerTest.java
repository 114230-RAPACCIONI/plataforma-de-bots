package com.tomirapaccioni.botplatform.identity.controller;

import com.tomirapaccioni.botplatform.identity.application.dto.*;
import com.tomirapaccioni.botplatform.identity.application.service.OrganizationService;
import com.tomirapaccioni.botplatform.identity.domain.Organization;
import com.tomirapaccioni.botplatform.identity.domain.OrganizationMember;
import com.tomirapaccioni.botplatform.identity.domain.OrganizationRole;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrganizationControllerTest {

    @Mock
    private OrganizationService organizationService;

    @InjectMocks
    private OrganizationController organizationController;

    private static final Long USER_ID = 1L;
    private static final Long ORG_ID = 10L;

    private Authentication authWithUserId(Long id) {
        return new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(id, null);
    }

    @Test
    void create_whenNotAuthenticated_returns401() {
        CreateOrganizationRequestDTO request = new CreateOrganizationRequestDTO();
        request.setName("Org");
        request.setSlug("org");

        ResponseEntity<?> response = organizationController.create(request, null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        verify(organizationService, never()).create(any(), any(), any());
    }

    @Test
    void create_whenValid_returns201() {
        CreateOrganizationRequestDTO request = new CreateOrganizationRequestDTO();
        request.setName("My Org");
        request.setSlug("my-org");
        Organization org = Organization.builder().id(ORG_ID).name("My Org").slug("my-org").ownerId(USER_ID).build();
        when(organizationService.create(USER_ID, "My Org", "my-org")).thenReturn(org);

        ResponseEntity<?> response = organizationController.create(request, authWithUserId(USER_ID));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isInstanceOf(OrganizationDTO.class);
    }

    @Test
    void create_whenIllegalArgument_returns400() {
        CreateOrganizationRequestDTO request = new CreateOrganizationRequestDTO();
        request.setName("Org");
        request.setSlug("existing");
        when(organizationService.create(USER_ID, "Org", "existing")).thenThrow(new IllegalArgumentException("Slug exists"));

        ResponseEntity<?> response = organizationController.create(request, authWithUserId(USER_ID));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void list_whenNotAuthenticated_returns401() {
        ResponseEntity<?> response = organizationController.list(null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void list_whenAuthenticated_returnsOrganizations() {
        Organization org = Organization.builder().id(ORG_ID).name("Org").slug("org").ownerId(USER_ID).build();
        when(organizationService.findByUserId(USER_ID)).thenReturn(List.of(org));

        ResponseEntity<?> response = organizationController.list(authWithUserId(USER_ID));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((List<?>) response.getBody()).hasSize(1);
    }

    @Test
    void getById_whenNotAuthenticated_returns401() {
        ResponseEntity<?> response = organizationController.getById(ORG_ID, null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void getById_whenNotFound_returns404() {
        when(organizationService.findByIdAndMember(ORG_ID, USER_ID, OrganizationRole.VIEWER)).thenReturn(Optional.empty());

        ResponseEntity<?> response = organizationController.getById(ORG_ID, authWithUserId(USER_ID));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void getById_whenFound_returnsOrg() {
        Organization org = Organization.builder().id(ORG_ID).name("Org").slug("org").build();
        when(organizationService.findByIdAndMember(ORG_ID, USER_ID, OrganizationRole.VIEWER)).thenReturn(Optional.of(org));

        ResponseEntity<?> response = organizationController.getById(ORG_ID, authWithUserId(USER_ID));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void getMembers_whenNotAuthenticated_returns401() {
        ResponseEntity<?> response = organizationController.getMembers(ORG_ID, null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void getMembers_whenNoRole_returns403() {
        when(organizationService.hasRoleAtLeast(ORG_ID, USER_ID, OrganizationRole.VIEWER)).thenReturn(false);

        ResponseEntity<?> response = organizationController.getMembers(ORG_ID, authWithUserId(USER_ID));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void getMembers_whenHasRole_returnsMembers() {
        when(organizationService.hasRoleAtLeast(ORG_ID, USER_ID, OrganizationRole.VIEWER)).thenReturn(true);
        OrganizationMemberDTO dto = new OrganizationMemberDTO();
        dto.setId(1L);
        when(organizationService.getMemberDTOs(ORG_ID)).thenReturn(List.of(dto));

        ResponseEntity<?> response = organizationController.getMembers(ORG_ID, authWithUserId(USER_ID));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((List<?>) response.getBody()).hasSize(1);
    }

    @Test
    void addMember_whenNotAuthenticated_returns401() {
        AddMemberRequestDTO request = new AddMemberRequestDTO();
        request.setEmailOrUserId("user@test.com");
        request.setRole(OrganizationRole.MEMBER);

        ResponseEntity<?> response = organizationController.addMember(ORG_ID, request, null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void addMember_whenValid_returns201() {
        AddMemberRequestDTO request = new AddMemberRequestDTO();
        request.setEmailOrUserId("user@test.com");
        request.setRole(OrganizationRole.MEMBER);
        OrganizationMemberDTO dto = new OrganizationMemberDTO();
        dto.setId(1L);
        when(organizationService.addMemberAndReturnDTO(ORG_ID, USER_ID, "user@test.com", OrganizationRole.MEMBER)).thenReturn(dto);

        ResponseEntity<?> response = organizationController.addMember(ORG_ID, request, authWithUserId(USER_ID));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    }

    @Test
    void addMember_whenSecurityException_returns403() {
        AddMemberRequestDTO request = new AddMemberRequestDTO();
        request.setEmailOrUserId("user@test.com");
        request.setRole(OrganizationRole.MEMBER);
        when(organizationService.addMemberAndReturnDTO(any(), any(), any(), any())).thenThrow(new SecurityException("Forbidden"));

        ResponseEntity<?> response = organizationController.addMember(ORG_ID, request, authWithUserId(USER_ID));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void removeMember_whenValid_returns204() {
        ResponseEntity<?> response = organizationController.removeMember(ORG_ID, 20L, authWithUserId(USER_ID));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        verify(organizationService).removeMember(ORG_ID, USER_ID, 20L);
    }

    @Test
    void removeMember_whenSecurityException_returns403() {
        doThrow(new SecurityException("Forbidden")).when(organizationService).removeMember(ORG_ID, USER_ID, 20L);

        ResponseEntity<?> response = organizationController.removeMember(ORG_ID, 20L, authWithUserId(USER_ID));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }
}
