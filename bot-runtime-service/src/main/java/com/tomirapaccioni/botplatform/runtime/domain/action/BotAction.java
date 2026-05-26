package com.tomirapaccioni.botplatform.runtime.domain.action;

import com.tomirapaccioni.botplatform.runtime.domain.conversation.ConversationContext;

public interface BotAction {
    ActionResult execute(ConversationContext context, ActionParams params);
    ActionType getActionType();
    default boolean requiresConfirmation() { return false; }
    default boolean validateParams(ActionParams params) { return params != null; }
}
