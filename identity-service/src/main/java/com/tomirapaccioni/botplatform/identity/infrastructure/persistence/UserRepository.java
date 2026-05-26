package com.tomirapaccioni.botplatform.identity.infrastructure.persistence;

import com.tomirapaccioni.botplatform.identity.domain.User;
import com.tomirapaccioni.botplatform.identity.domain.UserStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    Optional<User> findByVerificationToken(String token);

    long countByStatus(UserStatus status);

    /**
     * Lista usuarios para panel admin con filtros opcionales (email contiene, status).
     * Si email es null o vacío no filtra por email; si status es null no filtra por status.
     */
    @Query("SELECT u FROM User u WHERE ( :email IS NULL OR :email = '' OR LOWER(u.email) LIKE LOWER(CONCAT('%', :email, '%'))) AND ( :status IS NULL OR u.status = :status )")
    Page<User> findAllForAdmin(@Param("email") String email, @Param("status") UserStatus status, Pageable pageable);
}
