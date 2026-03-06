package com.tomirapaccioni.botplatform.subscription.application.service;

import com.tomirapaccioni.botplatform.contracts.SubscriptionPlan;
import com.tomirapaccioni.botplatform.subscription.application.dto.admin.AdminSubscriptionDetailDTO;
import com.tomirapaccioni.botplatform.subscription.application.dto.admin.AdminSubscriptionSummaryDTO;
import com.tomirapaccioni.botplatform.subscription.domain.SubscriptionStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Optional;

/** Consultas de solo lectura para panel super admin. */
public interface AdminQueryService {

    Page<AdminSubscriptionSummaryDTO> listSubscriptions(Pageable pageable, Long userIdFilter, SubscriptionStatus statusFilter, SubscriptionPlan planFilter);

    Optional<AdminSubscriptionDetailDTO> getSubscriptionDetail(Long subscriptionId);
}
