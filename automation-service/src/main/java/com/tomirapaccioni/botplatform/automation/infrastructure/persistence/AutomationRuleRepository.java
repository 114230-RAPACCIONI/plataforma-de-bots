package com.tomirapaccioni.botplatform.automation.infrastructure.persistence;

import com.tomirapaccioni.botplatform.automation.domain.AutomationRule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AutomationRuleRepository extends JpaRepository<AutomationRule, Long> {

    List<AutomationRule> findByUserIdAndActiveTrue(Long userId);

    List<AutomationRule> findByUserId(Long userId);

    List<AutomationRule> findByTriggerEventTypeAndActiveTrue(String triggerEventType);

    List<AutomationRule> findByUserIdAndTriggerEventTypeAndActiveTrue(Long userId, String triggerEventType);
}
