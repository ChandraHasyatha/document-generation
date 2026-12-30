package com.growfin.document_generation.service;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

import com.growfin.document_generation.dto.DocumentGenerationMessage;
import com.growfin.document_generation.exception.TemplateNotFoundException;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DocumentGenerationConsumerTest {

    @Mock
    private TemplateService templateService;

    private DocumentGenerationConsumer consumer;

    @BeforeEach
    void setUp() {
        consumer = new DocumentGenerationConsumer(templateService);
    }

    @Test
    void validatesTemplateForReceivedMessage() {
        DocumentGenerationMessage message = new DocumentGenerationMessage(
                UUID.randomUUID(), 42L, Instant.parse("2026-12-30T00:00:00Z"), Map.of("requestedBy", "api"));

        consumer.consume(message);

        verify(templateService).getTemplateById(42L);
    }

    @Test
    void propagatesProcessingFailureSoListenerDoesNotAcknowledgeItAsSuccessful() {
        DocumentGenerationMessage message = new DocumentGenerationMessage(
                UUID.randomUUID(), 99L, Instant.parse("2026-12-30T00:00:00Z"), Map.of());
        TemplateNotFoundException failure = new TemplateNotFoundException(99L);
        doThrow(failure).when(templateService).getTemplateById(99L);

        TemplateNotFoundException thrown = assertThrows(TemplateNotFoundException.class, () -> consumer.consume(message));

        assertSame(failure, thrown);
    }

    @Test
    void rejectsNullMessage() {
        assertThrows(IllegalArgumentException.class, () -> consumer.consume(null));
    }
}
