package com.growfin.document_generation.service;

import com.growfin.document_generation.config.RabbitMqConfig;
import com.growfin.document_generation.dto.DocumentGenerationMessage;
import com.growfin.document_generation.exception.DocumentGenerationPublishException;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

@Service
public class DocumentGenerationProducer {

    private final RabbitTemplate rabbitTemplate;

    public DocumentGenerationProducer(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public DocumentGenerationMessage publish(Long templateId, Map<String, String> metadata) {
        DocumentGenerationMessage message = new DocumentGenerationMessage(
                UUID.randomUUID(), templateId, Instant.now(), metadata);

        try {
            rabbitTemplate.convertAndSend(
                    RabbitMqConfig.DOCUMENT_GENERATION_EXCHANGE,
                    RabbitMqConfig.DOCUMENT_GENERATION_ROUTING_KEY,
                    message);
        } catch (AmqpException exception) {
            throw new DocumentGenerationPublishException(message.documentId(), exception);
        }

        return message;
    }
}
