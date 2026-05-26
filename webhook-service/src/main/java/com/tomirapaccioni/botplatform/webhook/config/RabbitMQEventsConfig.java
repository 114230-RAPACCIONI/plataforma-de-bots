package com.tomirapaccioni.botplatform.webhook.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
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
import org.springframework.amqp.rabbit.config.RetryInterceptorBuilder;

/**
 * Conexión a RabbitMQ y colas para consumir eventos cuando app.events.rabbitmq.enabled=true.
 * Colas: webhook.messages (message.responded), webhook.subscriptions (subscription.updated, limit.reached).
 */
@Configuration
@ConditionalOnProperty(name = "app.events.rabbitmq.enabled", havingValue = "true")
public class RabbitMQEventsConfig {

    public static final String EXCHANGE_MESSAGES = "platform.messages";
    public static final String EXCHANGE_SUBSCRIPTIONS = "platform.subscriptions";

    public static final String QUEUE_WEBHOOK_MESSAGES = "webhook.messages";
    public static final String QUEUE_WEBHOOK_SUBSCRIPTIONS = "webhook.subscriptions";

    public static final String EXCHANGE_DLX = "platform.dlx";
    public static final String ROUTING_KEY_WEBHOOK_DLQ = "webhook.failed";
    public static final String QUEUE_WEBHOOK_DLQ = "webhook.dlq";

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
        RepublishMessageRecoverer recoverer = new RepublishMessageRecoverer(rabbitTemplate, EXCHANGE_DLX, ROUTING_KEY_WEBHOOK_DLQ);
        factory.setAdviceChain(RetryInterceptorBuilder.stateless().retryOperations(retryTemplate).recoverer(recoverer).build());
        return factory;
    }

    @Bean
    public DirectExchange platformDlxExchange() {
        return new DirectExchange(EXCHANGE_DLX, true, false);
    }

    @Bean
    public Queue webhookDlq() {
        return new Queue(QUEUE_WEBHOOK_DLQ, true, false, false);
    }

    @Bean
    public Binding bindingWebhookDlq(Queue webhookDlq, DirectExchange platformDlxExchange) {
        return BindingBuilder.bind(webhookDlq).to(platformDlxExchange).with(ROUTING_KEY_WEBHOOK_DLQ);
    }

    @Bean
    public TopicExchange platformMessagesExchange() {
        return new TopicExchange(EXCHANGE_MESSAGES, true, false);
    }

    @Bean
    public TopicExchange platformSubscriptionsExchange() {
        return new TopicExchange(EXCHANGE_SUBSCRIPTIONS, true, false);
    }

    @Bean
    public Queue webhookMessagesQueue() {
        return new Queue(QUEUE_WEBHOOK_MESSAGES, true, false, false);
    }

    @Bean
    public Queue webhookSubscriptionsQueue() {
        return new Queue(QUEUE_WEBHOOK_SUBSCRIPTIONS, true, false, false);
    }

    @Bean
    public Binding bindingMessages(Queue webhookMessagesQueue, TopicExchange platformMessagesExchange) {
        return BindingBuilder.bind(webhookMessagesQueue).to(platformMessagesExchange).with("message.responded");
    }

    @Bean
    public Binding bindingBotPublished(Queue webhookMessagesQueue, TopicExchange platformMessagesExchange) {
        return BindingBuilder.bind(webhookMessagesQueue).to(platformMessagesExchange).with("bot.published");
    }

    @Bean
    public Binding bindingConversationClosed(Queue webhookMessagesQueue, TopicExchange platformMessagesExchange) {
        return BindingBuilder.bind(webhookMessagesQueue).to(platformMessagesExchange).with("conversation.closed");
    }

    @Bean
    public Binding bindingSubscriptionsUpdated(Queue webhookSubscriptionsQueue, TopicExchange platformSubscriptionsExchange) {
        return BindingBuilder.bind(webhookSubscriptionsQueue).to(platformSubscriptionsExchange).with("subscription.updated");
    }

    @Bean
    public Binding bindingSubscriptionsLimitReached(Queue webhookSubscriptionsQueue, TopicExchange platformSubscriptionsExchange) {
        return BindingBuilder.bind(webhookSubscriptionsQueue).to(platformSubscriptionsExchange).with("limit.reached");
    }
}
