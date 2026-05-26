package com.tomirapaccioni.botplatform.botcatalog.infrastructure.persistence;

import com.tomirapaccioni.botplatform.botcatalog.domain.Bot;
import com.tomirapaccioni.botplatform.botcatalog.domain.BotType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BotRepository extends JpaRepository<Bot, String> {

    List<Bot> findByTypeAndActiveTrue(BotType botType);

    List<Bot> findByUserId(Long userId);

    List<Bot> findByUserIdAndOrganizationIdIsNull(Long userId);

    long countByUserId(Long userId);

    List<Bot> findByOrganizationId(Long organizationId);

    Optional<Bot> findByIdAndUserId(String botId, Long userId);

    boolean existsByIdAndUserId(String botId, Long userId);

    boolean existsByIdAndOrganizationId(String botId, Long organizationId);

    long countByUserIdAndActiveTrue(Long userId);

    @Query("SELECT b FROM Bot b WHERE ( :userId IS NULL OR b.userId = :userId ) AND ( :organizationId IS NULL OR b.organizationId = :organizationId ) AND ( :active IS NULL OR b.active = :active )")
    Page<Bot> findAllForAdmin(@Param("userId") Long userId, @Param("organizationId") Long organizationId, @Param("active") Boolean active, Pageable pageable);
}
