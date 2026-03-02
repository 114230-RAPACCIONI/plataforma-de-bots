package com.tomirapaccioni.botplatform.identity.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class OrganizationRoleUtilsTest {

    @Test
    void roleAtLeast_ownerHasAllRoles() {
        assertThat(OrganizationRoleUtils.roleAtLeast(OrganizationRole.OWNER, OrganizationRole.OWNER)).isTrue();
        assertThat(OrganizationRoleUtils.roleAtLeast(OrganizationRole.OWNER, OrganizationRole.ADMIN)).isTrue();
        assertThat(OrganizationRoleUtils.roleAtLeast(OrganizationRole.OWNER, OrganizationRole.MEMBER)).isTrue();
        assertThat(OrganizationRoleUtils.roleAtLeast(OrganizationRole.OWNER, OrganizationRole.VIEWER)).isTrue();
    }

    @Test
    void roleAtLeast_adminHasAdminAndBelow() {
        assertThat(OrganizationRoleUtils.roleAtLeast(OrganizationRole.ADMIN, OrganizationRole.ADMIN)).isTrue();
        assertThat(OrganizationRoleUtils.roleAtLeast(OrganizationRole.ADMIN, OrganizationRole.MEMBER)).isTrue();
        assertThat(OrganizationRoleUtils.roleAtLeast(OrganizationRole.ADMIN, OrganizationRole.VIEWER)).isTrue();
        assertThat(OrganizationRoleUtils.roleAtLeast(OrganizationRole.ADMIN, OrganizationRole.OWNER)).isFalse();
    }

    @Test
    void roleAtLeast_viewerOnlyHasViewer() {
        assertThat(OrganizationRoleUtils.roleAtLeast(OrganizationRole.VIEWER, OrganizationRole.VIEWER)).isTrue();
        assertThat(OrganizationRoleUtils.roleAtLeast(OrganizationRole.VIEWER, OrganizationRole.MEMBER)).isFalse();
        assertThat(OrganizationRoleUtils.roleAtLeast(OrganizationRole.VIEWER, OrganizationRole.ADMIN)).isFalse();
        assertThat(OrganizationRoleUtils.roleAtLeast(OrganizationRole.VIEWER, OrganizationRole.OWNER)).isFalse();
    }

    @Test
    void roleAtLeast_memberHasMemberAndViewer() {
        assertThat(OrganizationRoleUtils.roleAtLeast(OrganizationRole.MEMBER, OrganizationRole.MEMBER)).isTrue();
        assertThat(OrganizationRoleUtils.roleAtLeast(OrganizationRole.MEMBER, OrganizationRole.VIEWER)).isTrue();
        assertThat(OrganizationRoleUtils.roleAtLeast(OrganizationRole.MEMBER, OrganizationRole.ADMIN)).isFalse();
    }
}
