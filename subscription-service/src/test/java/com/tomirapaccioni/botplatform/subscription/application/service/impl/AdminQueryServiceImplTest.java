package com.tomirapaccioni.botplatform.subscription.application.service.impl;

import com.tomirapaccioni.botplatform.contracts.SubscriptionPlan;
import com.tomirapaccioni.botplatform.subscription.application.dto.admin.AdminSubscriptionDetailDTO;
import com.tomirapaccioni.botplatform.subscription.application.dto.admin.AdminSubscriptionSummaryDTO;
import com.tomirapaccioni.botplatform.subscription.domain.Subscription;
import com.tomirapaccioni.botplatform.subscription.domain.SubscriptionStatus;
import com.tomirapaccioni.botplatform.subscription.infrastructure.persistence.SubscriptionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminQueryServiceImplTest {

    @Mock
    private SubscriptionRepository subscriptionRepository;

    private AdminQueryServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new AdminQueryServiceImpl(subscriptionRepository);
    }

    @Test
    @DisplayName("GIVEN subscriptions in repo WHEN listSubscriptions THEN returns page of AdminSubscriptionSummaryDTO")
    void givenSubscriptions_whenListSubscriptions_thenReturnsPage() {
        // Given
        Subscription sub = Subscription.builder()
                .id(1L)
                .userId(10L)
                .plan(SubscriptionPlan.STARTER)
                .status(SubscriptionStatus.ACTIVE)
                .build();
        Page<Subscription> page = new PageImpl<>(List.of(sub));
        Pageable pageable = PageRequest.of(0, 10);
        when(subscriptionRepository.findAllForAdmin(null, null, null, pageable)).thenReturn(page);

        // When
        Page<AdminSubscriptionSummaryDTO> result = service.listSubscriptions(pageable, null, null, null);

        // Then
        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getPlan()).isEqualTo("STARTER");
        assertThat(result.getContent().get(0).getUserId()).isEqualTo(10L);
    }

    @Test
    @DisplayName("GIVEN subscription exists WHEN getSubscriptionDetail THEN returns AdminSubscriptionDetailDTO")
    void givenSubscriptionExists_whenGetSubscriptionDetail_thenReturnsDetail() {
        // Given
        Subscription sub = Subscription.builder()
                .id(5L)
                .userId(20L)
                .plan(SubscriptionPlan.PROFESSIONAL)
                .status(SubscriptionStatus.ACTIVE)
                .build();
        when(subscriptionRepository.findById(5L)).thenReturn(Optional.of(sub));

        // When
        Optional<AdminSubscriptionDetailDTO> result = service.getSubscriptionDetail(5L);

        // Then
        assertThat(result).isPresent();
        assertThat(result.get().getPlan()).isEqualTo("PROFESSIONAL");
        assertThat(result.get().getUserId()).isEqualTo(20L);
    }

    @Test
    @DisplayName("GIVEN subscription not found WHEN getSubscriptionDetail THEN returns empty")
    void givenSubscriptionNotFound_whenGetSubscriptionDetail_thenReturnsEmpty() {
        // Given
        when(subscriptionRepository.findById(999L)).thenReturn(Optional.empty());

        // When
        Optional<AdminSubscriptionDetailDTO> result = service.getSubscriptionDetail(999L);

        // Then
        assertThat(result).isEmpty();
    }
}
