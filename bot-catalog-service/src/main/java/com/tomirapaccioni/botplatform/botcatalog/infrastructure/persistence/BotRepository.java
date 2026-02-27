package com.tomirapaccioni.botplatform.botcatalog.infrastructure.persistence;

import com.tomirapaccioni.botplatform.botcatalog.domain.Bot;
import com.tomirapaccioni.botplatform.botcatalog.domain.BotType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BotRepository extends JpaRepository<Bot, String> {

    List<Bot> findByTypeAndActiveTrue(BotType botType);

    List<Bot> findByUserId(Long userId);

    List<Bot> findByUserIdAndOrganizationIdIsNull(Long userId);

    List<Bot> findByOrganizationId(Long organizationId);

    Optional<Bot> findByIdAndUserId(String botId, Long userId);

    boolean existsByIdAndUserId(String botId, Long userId);

    boolean existsByIdAndOrganizationId(String botId, Long organizationId);

    long countByUserIdAndActiveTrue(Long userId);
}
