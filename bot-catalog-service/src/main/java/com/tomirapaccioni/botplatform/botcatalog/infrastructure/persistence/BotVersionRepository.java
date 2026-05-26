package com.tomirapaccioni.botplatform.botcatalog.infrastructure.persistence;

import com.tomirapaccioni.botplatform.botcatalog.domain.BotVersion;
import com.tomirapaccioni.botplatform.botcatalog.domain.BotVersionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BotVersionRepository extends JpaRepository<BotVersion, Long> {

    List<BotVersion> findByBotIdOrderByVersionNumberDesc(String botId);

    Optional<BotVersion> findByIdAndBotId(Long id, String botId);

    Optional<BotVersion> findFirstByBotIdAndStatusOrderByVersionNumberDesc(String botId, BotVersionStatus status);
}
