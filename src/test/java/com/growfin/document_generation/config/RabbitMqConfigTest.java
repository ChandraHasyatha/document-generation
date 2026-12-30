package com.growfin.document_generation.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;

class RabbitMqConfigTest {

    private final RabbitMqConfig config = new RabbitMqConfig();

    @Test
    void declaresDurableDocumentGenerationQueue() {
        Queue queue = config.documentGenerationQueue();

        assertEquals("document-generation.queue", queue.getName());
        assertTrue(queue.isDurable());
        assertFalse(queue.isExclusive());
        assertFalse(queue.isAutoDelete());
    }

    @Test
    void declaresDurableDirectExchange() {
        DirectExchange exchange = config.documentGenerationExchange();

        assertEquals("document-generation.exchange", exchange.getName());
        assertTrue(exchange.isDurable());
        assertFalse(exchange.isAutoDelete());
    }

    @Test
    void bindsQueueToExchangeWithDocumentGenerationRoutingKey() {
        Binding binding = config.documentGenerationBinding(
                config.documentGenerationQueue(), config.documentGenerationExchange());

        assertEquals("document-generation.queue", binding.getDestination());
        assertEquals("document-generation.exchange", binding.getExchange());
        assertEquals("document-generation.generate", binding.getRoutingKey());
    }
}
