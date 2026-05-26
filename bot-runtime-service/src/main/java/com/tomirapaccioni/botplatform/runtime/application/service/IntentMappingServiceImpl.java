package com.tomirapaccioni.botplatform.runtime.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class IntentMappingServiceImpl implements IntentMappingService {

    @Override
    public Optional<String> resolveActionType(String intentName, String botType, Long ownerUserId) {
        return Optional.of("AI_RESPONSE");
    }
}
