package com.growfin.document_generation.service;

import com.growfin.document_generation.config.RabbitMqConfig;
import com.growfin.document_generation.dto.DocumentGenerationMessage;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Service;

@Service
public class DocumentGenerationConsumer {

    private static final Logger LOGGER = LoggerFactory.getLogger(DocumentGenerationConsumer.class);

    private final TemplateService templateService;

    public DocumentGenerationConsumer(TemplateService templateService) {
        this.templateService = templateService;
    }

    @RabbitListener(queues = RabbitMqConfig.DOCUMENT_GENERATION_QUEUE)
    public void consume(DocumentGenerationMessage message) {
        UUID documentId = message == null ? null : message.documentId();
        Long templateId = message == null ? null : message.templateId();
        LOGGER.info("Received document generation message: documentId={}, templateId={}", documentId, templateId);

        try {
            if (message == null) {
                throw new IllegalArgumentException("Document generation message is required");
            }

            templateService.getTemplateById(message.templateId());
            LOGGER.info(
                    "Validated document generation request: documentId={}, templateId={}; PDF generation and storage are not connected to this consumer",
                    documentId,
                    templateId);
        } catch (RuntimeException exception) {
            LOGGER.error(
                    "Document generation message processing failed: documentId={}, templateId={}",
                    documentId,
                    templateId,
                    exception);
            throw exception;
        }
    }
}
