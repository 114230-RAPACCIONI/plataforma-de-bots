package com.tomirapaccioni.botplatform.crm.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(name = "app.events.rabbitmq.enabled", havingValue = "true")
public class RabbitMQEventsConfig {

    public static final String EXCHANGE_MESSAGES = "platform.messages";
    public static final String QUEUE_CRM_CONVERSATIONS = "crm.conversations";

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
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(ConnectionFactory rabbitConnectionFactory) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(rabbitConnectionFactory);
        return factory;
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory rabbitConnectionFactory) {
        return new RabbitTemplate(rabbitConnectionFactory);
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
}
