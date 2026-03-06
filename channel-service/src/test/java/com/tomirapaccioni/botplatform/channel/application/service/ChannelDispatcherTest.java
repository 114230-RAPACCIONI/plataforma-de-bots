package com.tomirapaccioni.botplatform.channel.application.service;

import com.tomirapaccioni.botplatform.channel.application.port.ChannelAdapter;
import com.tomirapaccioni.botplatform.channel.infrastructure.adapter.TelegramChannelAdapter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("ChannelDispatcher")
class ChannelDispatcherTest {

    @Mock
    private TelegramChannelAdapter telegramAdapter;

    private ChannelDispatcher dispatcher;

    @BeforeEach
    void setUp() {
        when(telegramAdapter.getChannelType()).thenReturn("telegram");
        dispatcher = new ChannelDispatcher(List.of(telegramAdapter));
    }

    @Test
    @DisplayName("getAdapter - telegram retorna adaptador")
    void getAdapter_telegram_returnsAdapter() {
        assertThat(dispatcher.getAdapter("telegram")).contains(telegramAdapter);
    }

    @Test
    @DisplayName("getAdapter - canal inexistente retorna empty")
    void getAdapter_unknown_returnsEmpty() {
        assertThat(dispatcher.getAdapter("unknown")).isEmpty();
    }

    @Test
    @DisplayName("getAdapter - null retorna empty")
    void getAdapter_null_returnsEmpty() {
        assertThat(dispatcher.getAdapter(null)).isEmpty();
    }
}
