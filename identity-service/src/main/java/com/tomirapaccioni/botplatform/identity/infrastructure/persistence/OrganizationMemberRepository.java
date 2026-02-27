package com.tomirapaccioni.botplatform.identity.infrastructure.persistence;

import com.tomirapaccioni.botplatform.identity.domain.OrganizationMember;
import com.tomirapaccioni.botplatform.identity.domain.OrganizationRole;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OrganizationMemberRepository extends JpaRepository<OrganizationMember, Long> {

    List<OrganizationMember> findByUserIdOrderByJoinedAtDesc(Long userId);

    List<OrganizationMember> findByOrganizationIdOrderByRoleAsc(Long organizationId);

    Optional<OrganizationMember> findByOrganizationIdAndUserId(Long organizationId, Long userId);

    boolean existsByOrganizationIdAndUserId(Long organizationId, Long userId);

    void deleteByOrganizationIdAndUserId(Long organizationId, Long userId);
}
