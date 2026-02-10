package com.tomirapaccioni.botplatform.identity.application.port;

public interface TokenProvider {

    String generateToken(Long userId, String email);

    String generateRefreshToken(Long userId, String email);

    Long extractUserId(String token);

    String extractEmail(String token);

    Boolean validateToken(String token, String email);

    Boolean validateRefreshToken(String token, String email);
}
