package com.freetravel.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(name = "freetravel.knowledge.rabbit.enabled", havingValue = "true")
public class KnowledgeRabbitConfig {

    @Bean
    DirectExchange knowledgeIngestExchange(KnowledgeProperties properties) {
        return new DirectExchange(properties.getRabbit().getIngestExchange(), true, false);
    }

    @Bean
    Queue knowledgeIngestQueue(KnowledgeProperties properties) {
        return QueueBuilder.durable(properties.getRabbit().getIngestQueue()).build();
    }

    @Bean
    Binding knowledgeIngestBinding(Queue knowledgeIngestQueue, DirectExchange knowledgeIngestExchange, KnowledgeProperties properties) {
        return BindingBuilder.bind(knowledgeIngestQueue)
                .to(knowledgeIngestExchange)
                .with(properties.getRabbit().getIngestRoutingKey());
    }
}
