package com.tomirapaccioni.botplatform.runtime.application.service;

import java.util.Optional;

public interface IntentMappingService {
    Optional<String> resolveActionType(String intentName, String botType, Long ownerUserId);
}
