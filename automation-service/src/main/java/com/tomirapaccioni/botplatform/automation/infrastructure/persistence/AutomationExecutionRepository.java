package com.tomirapaccioni.botplatform.automation.infrastructure.persistence;

import com.tomirapaccioni.botplatform.automation.domain.AutomationExecution;
import com.tomirapaccioni.botplatform.automation.domain.AutomationExecution.ExecutionStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AutomationExecutionRepository extends JpaRepository<AutomationExecution, Long> {

    Optional<AutomationExecution> findByEventIdAndRuleId(String eventId, Long ruleId);

    boolean existsByEventIdAndRuleIdAndStatusIn(String eventId, Long ruleId, List<ExecutionStatus> statuses);

    List<AutomationExecution> findByRuleIdOrderByExecutedAtDesc(Long ruleId, Pageable pageable);
}
