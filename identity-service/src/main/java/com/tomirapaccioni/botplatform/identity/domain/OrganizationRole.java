package com.tomirapaccioni.botplatform.identity.domain;

/**
 * Roles en organizaciones. Orden de permisos: OWNER > ADMIN > MEMBER > VIEWER.
 */
public enum OrganizationRole {
    OWNER,   // Todo: eliminar org, transferir, gestionar miembros
    ADMIN,   // Gestionar miembros (excepto OWNER), recursos de la org
    MEMBER,  // Crear/editar bots, API keys en la org
    VIEWER   // Solo lectura
}
