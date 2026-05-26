package com.tomirapaccioni.botplatform.identity.application.service;

import com.tomirapaccioni.botplatform.identity.application.dto.OrganizationMemberDTO;
import com.tomirapaccioni.botplatform.identity.application.mapper.OrganizationMemberMapper;
import com.tomirapaccioni.botplatform.identity.application.service.impl.OrganizationServiceImpl;
import com.tomirapaccioni.botplatform.identity.domain.Organization;
import com.tomirapaccioni.botplatform.identity.domain.OrganizationMember;
import com.tomirapaccioni.botplatform.identity.domain.OrganizationRole;
import com.tomirapaccioni.botplatform.identity.domain.User;
import com.tomirapaccioni.botplatform.identity.infrastructure.persistence.OrganizationMemberRepository;
import com.tomirapaccioni.botplatform.identity.infrastructure.persistence.OrganizationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrganizationServiceTest {

    @Mock
    private OrganizationRepository organizationRepository;
    @Mock
    private OrganizationMemberRepository memberRepository;
    @Mock
    private UserService userService;
    @Spy
    private OrganizationMemberMapper memberMapper = new OrganizationMemberMapper();

    @InjectMocks
    private OrganizationServiceImpl organizationService;

    private static final Long ORG_ID = 1L;
    private static final Long USER_ID = 10L;
    private static final Long OWNER_ID = 5L;

    @Test
    void create_whenOwnerIdNull_throwsIllegalArgumentException() {
        assertThatThrownBy(() -> organizationService.create(null, "Org", "slug"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ownerUserId");
    }

    @Test
    void create_whenNameBlank_throwsIllegalArgumentException() {
        assertThatThrownBy(() -> organizationService.create(OWNER_ID, "  ", "slug"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("name");
    }

    @Test
    void create_whenSlugExists_throwsIllegalArgumentException() {
        when(organizationRepository.existsBySlug("my-org")).thenReturn(true);

        assertThatThrownBy(() -> organizationService.create(OWNER_ID, "My Org", "my-org"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ya existe");
    }

    @Test
    void create_whenValid_createsOrgAndOwnerMember() {
        Organization org = Organization.builder().id(ORG_ID).name("My Org").slug("my-org").ownerId(OWNER_ID).build();
        when(organizationRepository.existsBySlug("my-org")).thenReturn(false);
        when(organizationRepository.save(any(Organization.class))).thenReturn(org);

        Organization result = organizationService.create(OWNER_ID, "My Org", "my-org");

        assertThat(result.getName()).isEqualTo("My Org");
        assertThat(result.getSlug()).isEqualTo("my-org");
        verify(memberRepository).save(argThat((OrganizationMember m) ->
                m.getOrganizationId().equals(ORG_ID) && m.getUserId().equals(OWNER_ID) && m.getRole() == OrganizationRole.OWNER));
    }

    @Test
    void create_normalizesSlugFromName() {
        // "Test Org!" -> "test-org-" (replaceAll convierte ! en -)
        Organization org = Organization.builder().id(ORG_ID).name("Test Org!").slug("test-org-").ownerId(OWNER_ID).build();
        when(organizationRepository.existsBySlug("test-org-")).thenReturn(false);
        when(organizationRepository.save(any(Organization.class))).thenReturn(org);

        organizationService.create(OWNER_ID, "Test Org!", null);

        verify(organizationRepository).save(argThat(o -> "test-org-".equals(o.getSlug())));
    }

    @Test
    void findByUserId_whenNull_returnsEmpty() {
        assertThat(organizationService.findByUserId(null)).isEmpty();
    }

    @Test
    void findByUserId_whenHasMemberships_returnsOrgs() {
        OrganizationMember m1 = OrganizationMember.builder().organizationId(1L).userId(USER_ID).build();
        Organization org1 = Organization.builder().id(1L).name("Org1").slug("org1").build();
        when(memberRepository.findByUserIdOrderByJoinedAtDesc(USER_ID)).thenReturn(List.of(m1));
        when(organizationRepository.findById(1L)).thenReturn(Optional.of(org1));

        List<Organization> result = organizationService.findByUserId(USER_ID);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getName()).isEqualTo("Org1");
    }

    @Test
    void findById_whenNull_returnsEmpty() {
        assertThat(organizationService.findById(null)).isEmpty();
    }

    @Test
    void getMembership_whenNullIds_returnsEmpty() {
        assertThat(organizationService.getMembership(null, USER_ID)).isEmpty();
        assertThat(organizationService.getMembership(ORG_ID, null)).isEmpty();
    }

    @Test
    void getMembership_whenExists_returnsMember() {
        OrganizationMember member = OrganizationMember.builder().organizationId(ORG_ID).userId(USER_ID).role(OrganizationRole.ADMIN).build();
        when(memberRepository.findByOrganizationIdAndUserId(ORG_ID, USER_ID)).thenReturn(Optional.of(member));

        Optional<OrganizationMember> result = organizationService.getMembership(ORG_ID, USER_ID);

        assertThat(result).isPresent();
        assertThat(result.get().getRole()).isEqualTo(OrganizationRole.ADMIN);
    }

    @Test
    void hasRoleAtLeast_whenNoMembership_returnsFalse() {
        when(memberRepository.findByOrganizationIdAndUserId(ORG_ID, USER_ID)).thenReturn(Optional.empty());

        assertThat(organizationService.hasRoleAtLeast(ORG_ID, USER_ID, OrganizationRole.VIEWER)).isFalse();
    }

    @Test
    void hasRoleAtLeast_whenAdminAndViewerRequired_returnsTrue() {
        OrganizationMember member = OrganizationMember.builder().role(OrganizationRole.ADMIN).build();
        when(memberRepository.findByOrganizationIdAndUserId(ORG_ID, USER_ID)).thenReturn(Optional.of(member));

        assertThat(organizationService.hasRoleAtLeast(ORG_ID, USER_ID, OrganizationRole.VIEWER)).isTrue();
    }

    @Test
    void getMembers_whenNullOrgId_returnsEmpty() {
        assertThat(organizationService.getMembers(null)).isEmpty();
    }

    @Test
    void getMemberDTOs_returnsEnrichedDTOs() {
        OrganizationMember member = OrganizationMember.builder().id(1L).organizationId(ORG_ID).userId(USER_ID).role(OrganizationRole.ADMIN).joinedAt(LocalDateTime.now()).build();
        User user = User.builder().id(USER_ID).email("u@test.com").name("User").build();
        when(memberRepository.findByOrganizationIdOrderByRoleAsc(ORG_ID)).thenReturn(List.of(member));
        when(userService.findById(USER_ID)).thenReturn(Optional.of(user));

        List<OrganizationMemberDTO> result = organizationService.getMemberDTOs(ORG_ID);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getUserEmail()).isEqualTo("u@test.com");
        assertThat(result.get(0).getUserName()).isEqualTo("User");
    }

    @Test
    void addMember_whenNotAdmin_throwsSecurityException() {
        when(memberRepository.findByOrganizationIdAndUserId(ORG_ID, USER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> organizationService.addMember(ORG_ID, USER_ID, "other@test.com", OrganizationRole.MEMBER))
                .isInstanceOf(SecurityException.class)
                .hasMessageContaining("permiso");
    }

    @Test
    void addMember_whenRoleOwner_throwsIllegalArgumentException() {
        OrganizationMember adminMember = OrganizationMember.builder().role(OrganizationRole.ADMIN).build();
        when(memberRepository.findByOrganizationIdAndUserId(ORG_ID, USER_ID)).thenReturn(Optional.of(adminMember));

        assertThatThrownBy(() -> organizationService.addMember(ORG_ID, USER_ID, "other@test.com", OrganizationRole.OWNER))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("OWNER");
    }

    @Test
    void addMember_whenUserNotFound_throwsIllegalArgumentException() {
        OrganizationMember adminMember = OrganizationMember.builder().role(OrganizationRole.ADMIN).build();
        when(memberRepository.findByOrganizationIdAndUserId(ORG_ID, USER_ID)).thenReturn(Optional.of(adminMember));
        when(userService.findByEmail("unknown@test.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> organizationService.addMember(ORG_ID, USER_ID, "unknown@test.com", OrganizationRole.MEMBER))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("no encontrado");
    }

    @Test
    void addMember_whenAlreadyMember_throwsIllegalArgumentException() {
        OrganizationMember adminMember = OrganizationMember.builder().role(OrganizationRole.ADMIN).build();
        User targetUser = User.builder().id(20L).email("target@test.com").build();
        when(memberRepository.findByOrganizationIdAndUserId(ORG_ID, USER_ID)).thenReturn(Optional.of(adminMember));
        when(userService.findByEmail("target@test.com")).thenReturn(Optional.of(targetUser));
        when(memberRepository.existsByOrganizationIdAndUserId(ORG_ID, 20L)).thenReturn(true);

        assertThatThrownBy(() -> organizationService.addMember(ORG_ID, USER_ID, "target@test.com", OrganizationRole.MEMBER))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ya es miembro");
    }

    @Test
    void addMember_whenValidByEmail_addsMember() {
        OrganizationMember adminMember = OrganizationMember.builder().role(OrganizationRole.ADMIN).build();
        User targetUser = User.builder().id(20L).email("target@test.com").build();
        OrganizationMember newMember = OrganizationMember.builder().id(2L).organizationId(ORG_ID).userId(20L).role(OrganizationRole.MEMBER).build();
        when(memberRepository.findByOrganizationIdAndUserId(ORG_ID, USER_ID)).thenReturn(Optional.of(adminMember));
        when(userService.findByEmail("target@test.com")).thenReturn(Optional.of(targetUser));
        when(memberRepository.existsByOrganizationIdAndUserId(ORG_ID, 20L)).thenReturn(false);
        when(memberRepository.save(any(OrganizationMember.class))).thenReturn(newMember);

        OrganizationMember result = organizationService.addMember(ORG_ID, USER_ID, "target@test.com", OrganizationRole.MEMBER);

        assertThat(result.getUserId()).isEqualTo(20L);
        assertThat(result.getRole()).isEqualTo(OrganizationRole.MEMBER);
    }

    @Test
    void addMember_whenValidByUserId_addsMember() {
        OrganizationMember adminMember = OrganizationMember.builder().role(OrganizationRole.ADMIN).build();
        User targetUser = User.builder().id(20L).build();
        OrganizationMember newMember = OrganizationMember.builder().id(2L).organizationId(ORG_ID).userId(20L).role(OrganizationRole.VIEWER).build();
        when(memberRepository.findByOrganizationIdAndUserId(ORG_ID, USER_ID)).thenReturn(Optional.of(adminMember));
        when(userService.findById(20L)).thenReturn(Optional.of(targetUser));
        when(memberRepository.existsByOrganizationIdAndUserId(ORG_ID, 20L)).thenReturn(false);
        when(memberRepository.save(any(OrganizationMember.class))).thenReturn(newMember);

        OrganizationMember result = organizationService.addMember(ORG_ID, USER_ID, "20", OrganizationRole.VIEWER);

        assertThat(result.getUserId()).isEqualTo(20L);
    }

    @Test
    void removeMember_whenTargetNotMember_doesNothing() {
        when(memberRepository.findByOrganizationIdAndUserId(ORG_ID, 20L)).thenReturn(Optional.empty());

        organizationService.removeMember(ORG_ID, USER_ID, 20L);

        verify(memberRepository, never()).deleteByOrganizationIdAndUserId(any(), any());
    }

    @Test
    void removeMember_whenTargetIsOwner_throwsIllegalArgumentException() {
        OrganizationMember ownerMember = OrganizationMember.builder().role(OrganizationRole.OWNER).build();
        when(memberRepository.findByOrganizationIdAndUserId(ORG_ID, OWNER_ID)).thenReturn(Optional.of(ownerMember));

        assertThatThrownBy(() -> organizationService.removeMember(ORG_ID, USER_ID, OWNER_ID))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("dueño");
    }

    @Test
    void removeMember_whenSelfRemove_allowed() {
        OrganizationMember member = OrganizationMember.builder().role(OrganizationRole.MEMBER).build();
        when(memberRepository.findByOrganizationIdAndUserId(ORG_ID, USER_ID)).thenReturn(Optional.of(member));

        organizationService.removeMember(ORG_ID, USER_ID, USER_ID);

        verify(memberRepository).deleteByOrganizationIdAndUserId(ORG_ID, USER_ID);
    }

    @Test
    void removeMember_whenAdminRemovesMember_allowed() {
        OrganizationMember targetMember = OrganizationMember.builder().role(OrganizationRole.MEMBER).build();
        OrganizationMember adminMember = OrganizationMember.builder().role(OrganizationRole.ADMIN).build();
        when(memberRepository.findByOrganizationIdAndUserId(ORG_ID, 20L)).thenReturn(Optional.of(targetMember));
        when(memberRepository.findByOrganizationIdAndUserId(ORG_ID, USER_ID)).thenReturn(Optional.of(adminMember));

        organizationService.removeMember(ORG_ID, USER_ID, 20L);

        verify(memberRepository).deleteByOrganizationIdAndUserId(ORG_ID, 20L);
    }

    @Test
    void findByIdAndMember_whenNoRole_returnsEmpty() {
        when(memberRepository.findByOrganizationIdAndUserId(ORG_ID, USER_ID)).thenReturn(Optional.empty());

        assertThat(organizationService.findByIdAndMember(ORG_ID, USER_ID, OrganizationRole.VIEWER)).isEmpty();
    }

    @Test
    void findByIdAndMember_whenHasRole_returnsOrg() {
        Organization org = Organization.builder().id(ORG_ID).name("Org").slug("org").build();
        OrganizationMember member = OrganizationMember.builder().role(OrganizationRole.VIEWER).build();
        when(memberRepository.findByOrganizationIdAndUserId(ORG_ID, USER_ID)).thenReturn(Optional.of(member));
        when(organizationRepository.findById(ORG_ID)).thenReturn(Optional.of(org));

        Optional<Organization> result = organizationService.findByIdAndMember(ORG_ID, USER_ID, OrganizationRole.VIEWER);

        assertThat(result).contains(org);
    }
}
