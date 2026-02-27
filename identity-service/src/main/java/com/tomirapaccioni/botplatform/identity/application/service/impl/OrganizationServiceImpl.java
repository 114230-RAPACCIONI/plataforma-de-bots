package com.tomirapaccioni.botplatform.identity.application.service.impl;

import com.tomirapaccioni.botplatform.identity.application.service.OrganizationService;
import com.tomirapaccioni.botplatform.identity.application.service.UserService;
import com.tomirapaccioni.botplatform.identity.domain.Organization;
import com.tomirapaccioni.botplatform.identity.domain.OrganizationMember;
import com.tomirapaccioni.botplatform.identity.domain.OrganizationRole;
import com.tomirapaccioni.botplatform.identity.domain.User;
import com.tomirapaccioni.botplatform.identity.infrastructure.persistence.OrganizationMemberRepository;
import com.tomirapaccioni.botplatform.identity.infrastructure.persistence.OrganizationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrganizationServiceImpl implements OrganizationService {

    private final OrganizationRepository organizationRepository;
    private final OrganizationMemberRepository memberRepository;
    private final UserService userService;

    @Override
    @Transactional
    public Organization create(Long ownerUserId, String name, String slug) {
        if (ownerUserId == null || name == null || name.isBlank()) throw new IllegalArgumentException("ownerUserId y name son requeridos");
        String s = (slug != null && !slug.isBlank()) ? slug.trim().toLowerCase().replaceAll("[^a-z0-9-]", "-") : name.trim().toLowerCase().replaceAll("[^a-z0-9-]", "-");
        if (s.isEmpty()) s = "org-" + System.currentTimeMillis();
        if (organizationRepository.existsBySlug(s)) throw new IllegalArgumentException("La organización con slug '" + s + "' ya existe");
        Organization org = Organization.builder().name(name.trim()).slug(s).ownerId(ownerUserId).build();
        org = organizationRepository.save(org);
        OrganizationMember owner = OrganizationMember.builder().organizationId(org.getId()).userId(ownerUserId).role(OrganizationRole.OWNER).build();
        memberRepository.save(owner);
        log.info("Organization created: id={} slug={} owner={}", org.getId(), org.getSlug(), ownerUserId);
        return org;
    }

    @Override
    public List<Organization> findByUserId(Long userId) {
        if (userId == null) return List.of();
        return memberRepository.findByUserIdOrderByJoinedAtDesc(userId).stream()
                .map(m -> organizationRepository.findById(m.getOrganizationId()))
                .filter(Optional::isPresent)
                .map(Optional::get)
                .distinct()
                .toList();
    }

    @Override
    public Optional<Organization> findById(Long id) {
        return id != null ? organizationRepository.findById(id) : Optional.empty();
    }

    @Override
    public Optional<OrganizationMember> getMembership(Long organizationId, Long userId) {
        if (organizationId == null || userId == null) return Optional.empty();
        return memberRepository.findByOrganizationIdAndUserId(organizationId, userId);
    }

    @Override
    public boolean hasRoleAtLeast(Long organizationId, Long userId, OrganizationRole minRole) {
        Optional<OrganizationMember> m = getMembership(organizationId, userId);
        if (m.isEmpty()) return false;
        return roleAtLeast(m.get().getRole(), minRole);
    }

    @Override
    public List<OrganizationMember> getMembers(Long organizationId) {
        if (organizationId == null) return List.of();
        return memberRepository.findByOrganizationIdOrderByRoleAsc(organizationId);
    }

    @Override
    @Transactional
    public OrganizationMember addMember(Long organizationId, Long invitedByUserId, String emailOrUserId, OrganizationRole role) {
        if (!hasRoleAtLeast(organizationId, invitedByUserId, OrganizationRole.ADMIN))
            throw new SecurityException("No tienes permiso para invitar miembros");
        if (role == OrganizationRole.OWNER) throw new IllegalArgumentException("No se puede asignar rol OWNER por invitación");
        Long targetUserId = resolveUserId(emailOrUserId);
        if (targetUserId == null) throw new IllegalArgumentException("Usuario no encontrado: " + emailOrUserId);
        if (memberRepository.existsByOrganizationIdAndUserId(organizationId, targetUserId))
            throw new IllegalArgumentException("El usuario ya es miembro de la organización");
        OrganizationMember member = OrganizationMember.builder().organizationId(organizationId).userId(targetUserId).role(role).build();
        return memberRepository.save(member);
    }

    @Override
    @Transactional
    public void removeMember(Long organizationId, Long removedByUserId, Long targetUserId) {
        Optional<OrganizationMember> target = getMembership(organizationId, targetUserId);
        if (target.isEmpty()) return;
        if (target.get().getRole() == OrganizationRole.OWNER) throw new IllegalArgumentException("No se puede eliminar al dueño de la organización");
        boolean selfRemove = targetUserId.equals(removedByUserId);
        if (!selfRemove && !hasRoleAtLeast(organizationId, removedByUserId, OrganizationRole.ADMIN))
            throw new SecurityException("No tienes permiso para eliminar miembros");
        if (!selfRemove && getMembership(organizationId, removedByUserId).isEmpty())
            throw new SecurityException("No eres miembro");
        memberRepository.deleteByOrganizationIdAndUserId(organizationId, targetUserId);
    }

    @Override
    public Optional<Organization> findByIdAndMember(Long organizationId, Long userId, OrganizationRole minRole) {
        if (!hasRoleAtLeast(organizationId, userId, minRole)) return Optional.empty();
        return findById(organizationId);
    }

    private boolean roleAtLeast(OrganizationRole has, OrganizationRole required) {
        return has.ordinal() <= required.ordinal(); // OWNER=0, VIEWER=3
    }

    private Long resolveUserId(String emailOrUserId) {
        if (emailOrUserId == null || emailOrUserId.isBlank()) return null;
        String trimmed = emailOrUserId.trim();
        try {
            long id = Long.parseLong(trimmed);
            return userService.findById(id).isPresent() ? id : null;
        } catch (NumberFormatException e) {
            return userService.findByEmail(trimmed).map(User::getId).orElse(null);
        }
    }
}
