package com.tomirapaccioni.botplatform.crm.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.config.RetryInterceptorBuilder;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.retry.RepublishMessageRecoverer;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.retry.backoff.ExponentialBackOffPolicy;
import org.springframework.retry.policy.SimpleRetryPolicy;
import org.springframework.retry.support.RetryTemplate;

@Configuration
@ConditionalOnProperty(name = "app.events.rabbitmq.enabled", havingValue = "true")
public class RabbitMQEventsConfig {

    public static final String EXCHANGE_MESSAGES = "platform.messages";
    public static final String QUEUE_CRM_CONVERSATIONS = "crm.conversations";

    public static final String EXCHANGE_DLX = "platform.dlx";
    public static final String ROUTING_KEY_CRM_DLQ = "crm.failed";
    public static final String QUEUE_CRM_DLQ = "crm.dlq";

    @Bean
    public ConnectionFactory rabbitConnectionFactory(org.springframework.core.env.Environment env) {
        String host = env.getProperty("spring.rabbitmq.host", "localhost");
        int port = env.getProperty("spring.rabbitmq.port", Integer.class, 5672);
        String username = env.getProperty("spring.rabbitmq.username", "guest");
        String password = env.getProperty("spring.rabbitmq.password", "guest");
        CachingConnectionFactory factory = new CachingConnectionFactory();
        factory.setHost(host);
        factory.setPort(port);
        factory.setUsername(username);
        factory.setPassword(password);
        return factory;
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory rabbitConnectionFactory) {
        return new RabbitTemplate(rabbitConnectionFactory);
    }

    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(ConnectionFactory rabbitConnectionFactory,
                                                                             RabbitTemplate rabbitTemplate) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(rabbitConnectionFactory);
        factory.setDefaultRequeueRejected(false);
        RetryTemplate retryTemplate = new RetryTemplate();
        retryTemplate.setRetryPolicy(new SimpleRetryPolicy(5));
        ExponentialBackOffPolicy backOff = new ExponentialBackOffPolicy();
        backOff.setInitialInterval(1000);
        backOff.setMultiplier(2.0);
        backOff.setMaxInterval(120_000);
        retryTemplate.setBackOffPolicy(backOff);
        RepublishMessageRecoverer recoverer = new RepublishMessageRecoverer(rabbitTemplate, EXCHANGE_DLX, ROUTING_KEY_CRM_DLQ);
        factory.setAdviceChain(RetryInterceptorBuilder.stateless().retryOperations(retryTemplate).recoverer(recoverer).build());
        return factory;
    }

    @Bean
    public DirectExchange platformDlxExchange() {
        return new DirectExchange(EXCHANGE_DLX, true, false);
    }

    @Bean
    public Queue crmDlq() {
        return new Queue(QUEUE_CRM_DLQ, true, false, false);
    }

    @Bean
    public Binding bindingCrmDlq(Queue crmDlq, DirectExchange platformDlxExchange) {
        return BindingBuilder.bind(crmDlq).to(platformDlxExchange).with(ROUTING_KEY_CRM_DLQ);
    }

    @Bean
    public TopicExchange platformMessagesExchange() {
        return new TopicExchange(EXCHANGE_MESSAGES, true, false);
    }

    @Bean
    public Queue crmConversationsQueue() {
        return new Queue(QUEUE_CRM_CONVERSATIONS, true, false, false);
    }

    @Bean
    public Binding bindingConversationCreated(Queue crmConversationsQueue, TopicExchange platformMessagesExchange) {
        return BindingBuilder.bind(crmConversationsQueue).to(platformMessagesExchange).with("conversation.created");
    }
    // Nota: conversation.closed NO se bindea a la queue de crm porque el flujo actual
    // (resolver contacto + linkear conversation) ya quedo cubierto en conversation.created.
    // Si en el futuro se quiere marcar la conversation como CERRADA en el CRM,
    // agregar el binding aqui + manejo en ConversationCreatedConsumer (filtrar por eventType).
}
