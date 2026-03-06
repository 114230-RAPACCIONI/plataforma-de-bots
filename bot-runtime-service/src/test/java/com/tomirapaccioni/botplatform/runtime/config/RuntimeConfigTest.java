package com.tomirapaccioni.botplatform.runtime.config;

import com.tomirapaccioni.botplatform.runtime.application.service.ActionService;
import com.tomirapaccioni.botplatform.runtime.infrastructure.action.AIResponseAction;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("RuntimeConfig")
class RuntimeConfigTest {

    @Mock
    private ActionService actionService;

    @Mock
    private AIResponseAction aiResponseAction;

    @InjectMocks
    private RuntimeConfig runtimeConfig;

    @Test
    @DisplayName("registerActions registra AIResponseAction")
    void registerActions_registraAccion() {
        runtimeConfig.registerActions();

        verify(actionService).registerAction(aiResponseAction);
    }
}

