package com.tomirapaccioni.botplatform.runtime.domain.action;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ActionResult {
    private Boolean success;
    private String message;
    private ActionResultData data;
    private String errorCode;
    private String errorMessage;
    private Boolean requiresMoreInfo;
    private String requiredInfoType;
    private Map<String, Object> metadata;

    public static ActionResultBuilder success(String message) {
        return ActionResult.builder().success(true).message(message).requiresMoreInfo(false);
    }

    public static ActionResultBuilder failure(String errorMessage) {
        return ActionResult.builder().success(false).errorMessage(errorMessage).requiresMoreInfo(false);
    }
}
