package com.tomirapaccioni.botplatform.identity.domain;

/**
 * Utilidades para comparación de roles de organización.
 * OWNER=0, ADMIN=1, MEMBER=2, VIEWER=3 — menor ordinal = más permisos.
 */
public final class OrganizationRoleUtils {

    private OrganizationRoleUtils() {
    }

    /**
     * Indica si el rol actual tiene al menos los permisos del rol requerido.
     */
    public static boolean roleAtLeast(OrganizationRole has, OrganizationRole required) {
        return has.ordinal() <= required.ordinal();
    }
}
