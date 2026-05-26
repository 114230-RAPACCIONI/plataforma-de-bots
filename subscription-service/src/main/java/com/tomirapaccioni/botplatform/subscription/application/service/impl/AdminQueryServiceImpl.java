package com.tomirapaccioni.botplatform.subscription.application.service.impl;

import com.tomirapaccioni.botplatform.contracts.SubscriptionPlan;
import com.tomirapaccioni.botplatform.subscription.application.dto.admin.AdminSubscriptionDetailDTO;
import com.tomirapaccioni.botplatform.subscription.application.dto.admin.AdminSubscriptionSummaryDTO;
import com.tomirapaccioni.botplatform.subscription.application.service.AdminQueryService;
import com.tomirapaccioni.botplatform.subscription.domain.SubscriptionStatus;
import com.tomirapaccioni.botplatform.subscription.infrastructure.persistence.SubscriptionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class AdminQueryServiceImpl implements AdminQueryService {

    private final SubscriptionRepository subscriptionRepository;

    @Override
    @Transactional(readOnly = true)
    public Page<AdminSubscriptionSummaryDTO> listSubscriptions(Pageable pageable, Long userIdFilter, SubscriptionStatus statusFilter, SubscriptionPlan planFilter) {
        return subscriptionRepository.findAllForAdmin(userIdFilter, statusFilter, planFilter, pageable)
                .map(AdminSubscriptionSummaryDTO::from);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AdminSubscriptionDetailDTO> getSubscriptionDetail(Long subscriptionId) {
        return subscriptionRepository.findById(subscriptionId)
                .map(AdminSubscriptionDetailDTO::from);
    }
}
