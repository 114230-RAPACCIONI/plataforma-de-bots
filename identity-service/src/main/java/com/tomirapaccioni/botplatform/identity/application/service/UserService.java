package com.tomirapaccioni.botplatform.identity.application.service;

import com.tomirapaccioni.botplatform.identity.domain.User;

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
}
