package com.tomirapaccioni.botplatform.identity.application.port;

public interface TokenProvider {

    /**
     * Genera access token con roles. Para usuarios normales usar superAdmin=false.
     */
    String generateToken(Long userId, String email, boolean superAdmin);

    /** @deprecated Use {@link #generateToken(Long, String, boolean)} */
    default String generateToken(Long userId, String email) {
        return generateToken(userId, email, false);
    }

    String generateRefreshToken(Long userId, String email);

    /**
     * Indica si el token contiene el rol ROLE_SUPER_ADMIN (para validación en gateway).
     */
    boolean hasSuperAdminRole(String token);

    Long extractUserId(String token);

    String extractEmail(String token);

    Boolean validateToken(String token, String email);

    Boolean validateRefreshToken(String token, String email);
}
