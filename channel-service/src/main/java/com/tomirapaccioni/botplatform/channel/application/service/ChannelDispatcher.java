package com.tomirapaccioni.botplatform.channel.application.service;

import com.tomirapaccioni.botplatform.channel.application.port.ChannelAdapter;
import com.tomirapaccioni.botplatform.channel.domain.ChannelConnection;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Dispatcher que enruta por tipo de canal al adaptador correspondiente.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChannelDispatcher {

    private final List<ChannelAdapter> adapters;
    private Map<String, ChannelAdapter> adapterByType;

    private Map<String, ChannelAdapter> getAdapterMap() {
        if (adapterByType == null) {
            adapterByType = adapters.stream()
                    .collect(Collectors.toMap(ChannelAdapter::getChannelType, Function.identity()));
        }
        return adapterByType;
    }

    public Optional<ChannelAdapter> getAdapter(String channelType) {
        if (channelType == null) return Optional.empty();
        return Optional.ofNullable(getAdapterMap().get(channelType.toLowerCase()));
    }
}
