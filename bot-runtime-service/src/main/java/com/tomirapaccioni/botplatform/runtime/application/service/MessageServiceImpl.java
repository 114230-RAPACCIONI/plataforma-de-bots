package com.tomirapaccioni.botplatform.runtime.application.service;

import com.tomirapaccioni.botplatform.runtime.application.dto.ConversationSummaryDTO;
import com.tomirapaccioni.botplatform.runtime.application.dto.MessageDTO;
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
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class MessageServiceImpl implements MessageService {

    private final ConversationContextRepository conversationContextRepository;

    @Override
    @Transactional
    public ConversationContext getOrCreateContext(String sessionId, String botId, String userId) {
        return getOrCreateContextWithCreated(sessionId, botId, userId).context();
    }

    @Override
    @Transactional
    public MessageService.GetOrCreateContextResult getOrCreateContextWithCreated(String sessionId, String botId, String userId) {
        Optional<ConversationContext> existing = conversationContextRepository.findBySessionId(sessionId);
        if (existing.isPresent()) {
            return new MessageService.GetOrCreateContextResult(existing.get(), false);
        }
        ConversationContext ctx = ConversationContext.builder()
                .sessionId(sessionId)
                .botId(botId)
                .userId(userId)
                .startTime(LocalDateTime.now())
                .lastActivity(LocalDateTime.now())
                .state("active")
                .build();
        ctx = conversationContextRepository.save(ctx);
        return new MessageService.GetOrCreateContextResult(ctx, true);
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

    @Override
    @Transactional(readOnly = true)
    public List<ConversationSummaryDTO> getConversationSummariesByUserId(String userId) {
        List<ConversationContext> contexts = conversationContextRepository.findByUserIdWithMessages(userId);
        return contexts.stream()
                .map(ctx -> ConversationSummaryDTO.builder()
                        .sessionId(ctx.getSessionId())
                        .botId(ctx.getBotId())
                        .userId(ctx.getUserId())
                        .messageCount(ctx.getMessages() != null ? ctx.getMessages().size() : 0)
                        .lastActivity(ctx.getLastActivity())
                        .build())
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<MessageDTO> getMessagesForSessionAndUser(String sessionId, String userId) {
        return conversationContextRepository.findBySessionIdAndUserId(sessionId, userId)
                .map(ctx -> {
                    List<Message> messages = ctx.getMessages() != null ? ctx.getMessages() : List.of();
                    return messages.stream()
                            .sorted((a, b) -> (a.getTimestamp() != null && b.getTimestamp() != null)
                                    ? a.getTimestamp().compareTo(b.getTimestamp())
                                    : 0)
                            .map(m -> MessageDTO.builder()
                                    .id(m.getId())
                                    .content(m.getContent())
                                    .role(m.getRole() != null ? m.getRole().name() : null)
                                    .sender(m.getSender())
                                    .timestamp(m.getTimestamp())
                                    .build())
                            .collect(Collectors.toList());
                })
                .orElse(List.of());
    }
}
