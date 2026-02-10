package com.tomirapaccioni.botplatform.runtime.application.service;

import com.tomirapaccioni.botplatform.runtime.domain.conversation.ConversationContext;
import com.tomirapaccioni.botplatform.runtime.domain.conversation.Message;
import com.tomirapaccioni.botplatform.runtime.infrastructure.persistence.ConversationContextRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class MessageServiceImpl implements MessageService {

    private final ConversationContextRepository conversationContextRepository;

    @Override
    @Transactional
    public ConversationContext getOrCreateContext(String sessionId, String botId, String userId) {
        return conversationContextRepository.findBySessionId(sessionId)
                .orElseGet(() -> {
                    ConversationContext ctx = ConversationContext.builder()
                            .sessionId(sessionId)
                            .botId(botId)
                            .userId(userId)
                            .startTime(LocalDateTime.now())
                            .lastActivity(LocalDateTime.now())
                            .state("active")
                            .build();
                    return conversationContextRepository.save(ctx);
                });
    }

    @Override
    @Transactional
    public void addMessage(ConversationContext context, Message message) {
        context.addMessage(message);
        conversationContextRepository.save(context);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ConversationContext> getContextBySessionId(String sessionId) {
        return conversationContextRepository.findBySessionId(sessionId);
    }

    @Override
    @Transactional
    public void updateContext(ConversationContext context) {
        conversationContextRepository.save(context);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Message> getLastMessages(ConversationContext context, int count) {
        return context.getLastMessages(count);
    }
}
