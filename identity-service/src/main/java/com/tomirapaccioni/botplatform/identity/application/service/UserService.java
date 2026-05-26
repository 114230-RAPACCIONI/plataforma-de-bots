package com.tomirapaccioni.botplatform.identity.application.service;

import com.tomirapaccioni.botplatform.identity.domain.User;
import com.tomirapaccioni.botplatform.identity.domain.UserStatus;

import java.util.Optional;

public interface UserService {

    boolean emailExists(String email);

    User createUser(String email, String password, String name, String company, String phone);

    Optional<User> validateCredentials(String email, String password);

    void updateLastLogin(Long userId);

    Optional<User> findById(Long id);

    Optional<User> findByVerificationToken(String token);

    Optional<User> findByEmail(String email);

    User save(User user);

    void updatePassword(Long userId, String newPlainPassword);

    /**
     * Elimina el usuario (p. ej. cuenta no verificada para poder volver a registrarse).
     */
    void delete(User user);

    /**
     * Cambia el estado del usuario (solo para uso admin interno).
     */
    void setUserStatus(Long userId, UserStatus status);

    /**
     * Marca el email como verificado (estado ACTIVE y quita token). Solo para uso admin interno.
     */
    void setEmailVerified(Long userId);
}
