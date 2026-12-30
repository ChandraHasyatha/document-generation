package com.growfin.document_generation.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

import com.growfin.document_generation.config.RabbitMqConfig;
import com.growfin.document_generation.dto.DocumentGenerationMessage;
import com.growfin.document_generation.exception.DocumentGenerationPublishException;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

@ExtendWith(MockitoExtension.class)
class DocumentGenerationProducerTest {

    @Mock
    private RabbitTemplate rabbitTemplate;

    private DocumentGenerationProducer producer;

    @BeforeEach
    void setUp() {
        producer = new DocumentGenerationProducer(rabbitTemplate);
    }

    @Test
    void publishesMessageToConfiguredExchangeAndRoutingKey() {
        Long templateId = 42L;
        Map<String, String> metadata = Map.of("requestedBy", "api", "correlationId", "corr-123");

        DocumentGenerationMessage published = producer.publish(templateId, metadata);

        ArgumentCaptor<DocumentGenerationMessage> messageCaptor = ArgumentCaptor.forClass(DocumentGenerationMessage.class);
        verify(rabbitTemplate).convertAndSend(
                eq(RabbitMqConfig.DOCUMENT_GENERATION_EXCHANGE),
                eq(RabbitMqConfig.DOCUMENT_GENERATION_ROUTING_KEY),
                messageCaptor.capture());

        DocumentGenerationMessage message = messageCaptor.getValue();
        assertEquals(published, message);
        assertNotNull(message.documentId());
        assertEquals(templateId, message.templateId());
        assertNotNull(message.requestedAt());
        assertEquals(metadata, message.metadata());
    }

    @Test
    void wrapsRabbitTemplateFailureWithDocumentIdContext() {
        AmqpException brokerFailure = new AmqpException("broker unavailable");
        doThrow(brokerFailure).when(rabbitTemplate).convertAndSend(
                eq(RabbitMqConfig.DOCUMENT_GENERATION_EXCHANGE),
                eq(RabbitMqConfig.DOCUMENT_GENERATION_ROUTING_KEY),
                any(DocumentGenerationMessage.class));

        DocumentGenerationPublishException exception = assertThrows(
                DocumentGenerationPublishException.class,
                () -> producer.publish(42L, Map.of("requestedBy", "api")));

        assertTrue(exception.getMessage().contains("document"));
        assertEquals(brokerFailure, exception.getCause());
    }

    @Test
    void rejectsInvalidTemplateIdBeforePublishing() {
        assertThrows(IllegalArgumentException.class, () -> producer.publish(0L, Map.of()));
    }
}
