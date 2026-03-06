package com.tomirapaccioni.botplatform.channel.application.service;

import com.tomirapaccioni.botplatform.channel.application.dto.BotMessageRequest;
import com.tomirapaccioni.botplatform.channel.domain.ChannelConnection;
import com.tomirapaccioni.botplatform.channel.infrastructure.integration.BotRuntimeClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * Procesa mensajes de canal: llama a bot-runtime y opcionalmente envía respuesta al canal.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChannelMessageProcessor {

    private final BotRuntimeClient botRuntimeClient;

    /**
     * Procesa un mensaje normalizado: envía a bot-runtime y retorna la respuesta.
     */
    public ProcessResult process(BotMessageRequest request, ChannelConnection connection) {
        if (request == null || connection == null) {
            return ProcessResult.failure("Request o conexión inválidos");
        }
        Map<String, Object> response = botRuntimeClient.processChannelMessage(request);
        if (response == null) {
            return ProcessResult.failure("Error al procesar mensaje en bot-runtime");
        }
        Boolean success = (Boolean) response.get("success");
        String message = (String) response.get("message");
        String errorMessage = (String) response.get("errorMessage");
        if (Boolean.TRUE.equals(success) && message != null) {
            return ProcessResult.success(message);
        }
        return ProcessResult.failure(errorMessage != null ? errorMessage : "Error desconocido");
    }

    public record ProcessResult(boolean success, String message) {
        static ProcessResult success(String message) {
            return new ProcessResult(true, message);
        }

        static ProcessResult failure(String error) {
            return new ProcessResult(false, error);
        }
    }
}
