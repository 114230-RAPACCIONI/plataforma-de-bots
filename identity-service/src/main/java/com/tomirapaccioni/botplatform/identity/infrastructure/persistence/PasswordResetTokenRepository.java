package com.tomirapaccioni.botplatform.identity.infrastructure.persistence;

import com.tomirapaccioni.botplatform.identity.domain.PasswordResetToken;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Optional;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Long> {

    Optional<PasswordResetToken> findByToken(String token);

    void deleteByExpiresAtBefore(Instant instant);
}
