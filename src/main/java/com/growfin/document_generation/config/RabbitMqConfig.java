package com.growfin.document_generation.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMqConfig {

    public static final String DOCUMENT_GENERATION_QUEUE = "document-generation.queue";
    public static final String DOCUMENT_GENERATION_EXCHANGE = "document-generation.exchange";
    public static final String DOCUMENT_GENERATION_ROUTING_KEY = "document-generation.generate";

    @Bean
    MessageConverter rabbitMessageConverter() {
        return new JacksonJsonMessageConverter();
    }

    @Bean
    Queue documentGenerationQueue() {
        return QueueBuilder.durable(DOCUMENT_GENERATION_QUEUE).build();
    }

    @Bean
    DirectExchange documentGenerationExchange() {
        return new DirectExchange(DOCUMENT_GENERATION_EXCHANGE, true, false);
    }

    @Bean
    Binding documentGenerationBinding(Queue documentGenerationQueue, DirectExchange documentGenerationExchange) {
        return BindingBuilder.bind(documentGenerationQueue)
                .to(documentGenerationExchange)
                .with(DOCUMENT_GENERATION_ROUTING_KEY);
    }
}
