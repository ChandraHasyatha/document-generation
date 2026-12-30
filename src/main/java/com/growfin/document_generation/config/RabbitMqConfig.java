package com.growfin.document_generation.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.retry.RepublishMessageRecoverer;
import org.springframework.amqp.rabbit.retry.MessageRecoverer;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMqConfig {

    public static final String DOCUMENT_GENERATION_QUEUE = "document-generation.queue";
    public static final String DOCUMENT_GENERATION_EXCHANGE = "document-generation.exchange";
    public static final String DOCUMENT_GENERATION_ROUTING_KEY = "document-generation.generate";
    public static final String DOCUMENT_GENERATION_DEAD_LETTER_QUEUE = "document-generation.dead-letter.queue";
    public static final String DOCUMENT_GENERATION_DEAD_LETTER_EXCHANGE = "document-generation.dead-letter.exchange";
    public static final String DOCUMENT_GENERATION_DEAD_LETTER_ROUTING_KEY = "document-generation.dead-letter";

    @Bean
    MessageConverter rabbitMessageConverter() {
        return new JacksonJsonMessageConverter();
    }

    @Bean
    Queue documentGenerationQueue() {
        return QueueBuilder.durable(DOCUMENT_GENERATION_QUEUE).build();
    }

    @Bean
    Queue documentGenerationDeadLetterQueue() {
        return QueueBuilder.durable(DOCUMENT_GENERATION_DEAD_LETTER_QUEUE).build();
    }

    @Bean
    DirectExchange documentGenerationExchange() {
        return new DirectExchange(DOCUMENT_GENERATION_EXCHANGE, true, false);
    }

    @Bean
    DirectExchange documentGenerationDeadLetterExchange() {
        return new DirectExchange(DOCUMENT_GENERATION_DEAD_LETTER_EXCHANGE, true, false);
    }

    @Bean
    Binding documentGenerationBinding(
            @Qualifier("documentGenerationQueue") Queue documentGenerationQueue,
            @Qualifier("documentGenerationExchange") DirectExchange documentGenerationExchange) {
        return BindingBuilder.bind(documentGenerationQueue)
                .to(documentGenerationExchange)
                .with(DOCUMENT_GENERATION_ROUTING_KEY);
    }

    @Bean
    Binding documentGenerationDeadLetterBinding(
            @Qualifier("documentGenerationDeadLetterQueue") Queue deadLetterQueue,
            @Qualifier("documentGenerationDeadLetterExchange") DirectExchange deadLetterExchange) {
        return BindingBuilder.bind(deadLetterQueue)
                .to(deadLetterExchange)
                .with(DOCUMENT_GENERATION_DEAD_LETTER_ROUTING_KEY);
    }

    @Bean
    MessageRecoverer documentGenerationMessageRecoverer(RabbitTemplate rabbitTemplate) {
        return new RepublishMessageRecoverer(
                rabbitTemplate,
                DOCUMENT_GENERATION_DEAD_LETTER_EXCHANGE,
                DOCUMENT_GENERATION_DEAD_LETTER_ROUTING_KEY);
    }
}
