package com.growfin.document_generation.service;

import com.growfin.document_generation.config.RabbitMqConfig;
import com.growfin.document_generation.dto.DocumentGenerationMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Service;

@Service
public class DocumentGenerationConsumer {

    private static final Logger LOGGER = LoggerFactory.getLogger(DocumentGenerationConsumer.class);

    private final DocumentGenerationWorker documentGenerationWorker;

    public DocumentGenerationConsumer(DocumentGenerationWorker documentGenerationWorker) {
        this.documentGenerationWorker = documentGenerationWorker;
    }

    @RabbitListener(queues = RabbitMqConfig.DOCUMENT_GENERATION_QUEUE)
    public void consume(DocumentGenerationMessage message) {
        String jobId = message == null ? null : String.valueOf(message.documentId());
        Long templateId = message == null ? null : message.templateId();
        String documentId = message == null || message.metadata() == null
                ? null
                : message.metadata().get("documentId");
        LOGGER.info(
                "Received document generation message: jobId={}, documentId={}, templateId={}",
                jobId,
                documentId,
                templateId);

        try {
            documentGenerationWorker.process(message);
            LOGGER.info("Finished document generation message: jobId={}, documentId={}", jobId, documentId);
        } catch (RuntimeException exception) {
            LOGGER.error(
                    "Document generation message processing failed: jobId={}, documentId={}, templateId={}",
                    jobId,
                    documentId,
                    templateId,
                    exception);
            throw exception;
        }
    }
}
