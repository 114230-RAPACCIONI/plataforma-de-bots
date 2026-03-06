package com.tomirapaccioni.botplatform.channel.infrastructure.adapter;

import com.tomirapaccioni.botplatform.channel.application.dto.BotMessageRequest;
import com.tomirapaccioni.botplatform.channel.application.port.ChannelAdapter;
import com.tomirapaccioni.botplatform.channel.domain.ChannelConnection;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class InstagramChannelAdapter implements ChannelAdapter {

    private static final String CHANNEL_TYPE = "instagram";

    private final InstagramMessageNormalizer normalizer;
    private final InstagramOutboundAdapter outboundAdapter;

    @Override
    public String getChannelType() {
        return CHANNEL_TYPE;
    }

    @Override
    public BotMessageRequest normalize(String payload, ChannelConnection connection) {
        return normalizer.normalize(payload, connection);
    }

    @Override
    public boolean sendMessage(ChannelConnection connection, String sessionId, String message) {
        return outboundAdapter.sendMessage(connection.getCredentials(), sessionId, message);
    }
}
