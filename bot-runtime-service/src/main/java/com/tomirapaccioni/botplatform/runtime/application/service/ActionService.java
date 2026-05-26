package com.tomirapaccioni.botplatform.runtime.application.service;

import com.tomirapaccioni.botplatform.runtime.domain.action.ActionParams;
import com.tomirapaccioni.botplatform.runtime.domain.action.ActionResult;
import com.tomirapaccioni.botplatform.runtime.domain.action.ActionType;
import com.tomirapaccioni.botplatform.runtime.domain.action.BotAction;
import com.tomirapaccioni.botplatform.runtime.domain.conversation.ConversationContext;
import com.tomirapaccioni.botplatform.runtime.domain.intent.Intent;

public interface ActionService {
    ActionResult executeAction(Intent intent, ConversationContext context);
    ActionResult executeActionByType(ActionType actionType, ConversationContext context, ActionParams params);
    void registerAction(BotAction action);
}
