package com.tomirapaccioni.botplatform.audit.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.config.RetryInterceptorBuilder;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.retry.RepublishMessageRecoverer;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.retry.backoff.ExponentialBackOffPolicy;
import org.springframework.retry.policy.SimpleRetryPolicy;
import org.springframework.retry.support.RetryTemplate;

/**
 * Conexión a RabbitMQ y colas para consumir eventos cuando app.events.rabbitmq.enabled=true.
 * audit.subscriptions, audit.payments, audit.messages.
 */
@Configuration
@ConditionalOnProperty(name = "app.events.rabbitmq.enabled", havingValue = "true")
public class RabbitMQEventsConfig {

    public static final String EXCHANGE_SUBSCRIPTIONS = "platform.subscriptions";
    public static final String EXCHANGE_PAYMENTS = "platform.payments";
    public static final String EXCHANGE_MESSAGES = "platform.messages";
    public static final String QUEUE_AUDIT_SUBSCRIPTIONS = "audit.subscriptions";
    public static final String QUEUE_AUDIT_PAYMENTS = "audit.payments";
    public static final String QUEUE_AUDIT_MESSAGES = "audit.messages";

    public static final String EXCHANGE_DLX = "platform.dlx";
    public static final String ROUTING_KEY_AUDIT_DLQ = "audit.failed";
    public static final String QUEUE_AUDIT_DLQ = "audit.dlq";

    @Bean
    public ConnectionFactory rabbitConnectionFactory(Environment env) {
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
        RepublishMessageRecoverer recoverer = new RepublishMessageRecoverer(rabbitTemplate, EXCHANGE_DLX, ROUTING_KEY_AUDIT_DLQ);
        factory.setAdviceChain(RetryInterceptorBuilder.stateless().retryOperations(retryTemplate).recoverer(recoverer).build());
        return factory;
    }

    @Bean
    public DirectExchange platformDlxExchange() {
        return new DirectExchange(EXCHANGE_DLX, true, false);
    }

    @Bean
    public Queue auditDlq() {
        return new Queue(QUEUE_AUDIT_DLQ, true, false, false);
    }

    @Bean
    public Binding bindingAuditDlq(Queue auditDlq, DirectExchange platformDlxExchange) {
        return BindingBuilder.bind(auditDlq).to(platformDlxExchange).with(ROUTING_KEY_AUDIT_DLQ);
    }

    @Bean
    public TopicExchange platformSubscriptionsExchange() {
        return new TopicExchange(EXCHANGE_SUBSCRIPTIONS, true, false);
    }

    @Bean
    public TopicExchange platformPaymentsExchange() {
        return new TopicExchange(EXCHANGE_PAYMENTS, true, false);
    }

    @Bean
    public TopicExchange platformMessagesExchange() {
        return new TopicExchange(EXCHANGE_MESSAGES, true, false);
    }

    @Bean
    public Queue auditSubscriptionsQueue() {
        return new Queue(QUEUE_AUDIT_SUBSCRIPTIONS, true, false, false);
    }

    @Bean
    public Queue auditPaymentsQueue() {
        return new Queue(QUEUE_AUDIT_PAYMENTS, true, false, false);
    }

    @Bean
    public Queue auditMessagesQueue() {
        return new Queue(QUEUE_AUDIT_MESSAGES, true, false, false);
    }

    @Bean
    public Binding bindingAuditSubscriptions(Queue auditSubscriptionsQueue, TopicExchange platformSubscriptionsExchange) {
        return BindingBuilder.bind(auditSubscriptionsQueue).to(platformSubscriptionsExchange).with("subscription.updated");
    }

    @Bean
    public Binding bindingAuditPaymentsApproved(Queue auditPaymentsQueue, TopicExchange platformPaymentsExchange) {
        return BindingBuilder.bind(auditPaymentsQueue).to(platformPaymentsExchange).with("payment.approved");
    }

    @Bean
    public Binding bindingAuditPaymentsFailed(Queue auditPaymentsQueue, TopicExchange platformPaymentsExchange) {
        return BindingBuilder.bind(auditPaymentsQueue).to(platformPaymentsExchange).with("payment.failed");
    }

    @Bean
    public Binding bindingAuditMessages(Queue auditMessagesQueue, TopicExchange platformMessagesExchange) {
        return BindingBuilder.bind(auditMessagesQueue).to(platformMessagesExchange).with("message.responded");
    }
}
