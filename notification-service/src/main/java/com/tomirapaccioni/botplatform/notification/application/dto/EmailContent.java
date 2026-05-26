package com.tomirapaccioni.botplatform.notification.application.dto;

import lombok.Builder;
import lombok.Value;

/**
 * Resultado del renderizado de una plantilla: asunto y cuerpo HTML.
 */
@Value
@Builder
public class EmailContent {
    String subject;
    String htmlBody;
}
