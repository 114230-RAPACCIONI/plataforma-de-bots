package com.tomirapaccioni.botplatform.crm.application.port;

/**
 * Puerto para publicar el evento contact.linked (infraestructura: RabbitMQ u otro).
 * La lógica de "cuándo" publicar vive en el servicio de aplicación.
 */
public interface ContactLinkedEventPublisher {

    void publishContactLinked(Long userId, Long contactId, String conversationId);
}
