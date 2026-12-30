package com.growfin.document_generation.service;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

import com.growfin.document_generation.dto.DocumentGenerationMessage;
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
    private DocumentGenerationWorker worker;

    private DocumentGenerationConsumer consumer;

    @BeforeEach
    void setUp() {
        consumer = new DocumentGenerationConsumer(worker);
    }

    @Test
    void delegatesMessageToWorker() {
        DocumentGenerationMessage message = message();

        consumer.consume(message);

        verify(worker).process(message);
    }

    @Test
    void propagatesWorkerFailureSoListenerUsesRetryAndDeadLetterHandling() {
        DocumentGenerationMessage message = message();
        IllegalStateException failure = new IllegalStateException("render failed");
        doThrow(failure).when(worker).process(message);

        IllegalStateException thrown = assertThrows(IllegalStateException.class, () -> consumer.consume(message));

        assertSame(failure, thrown);
    }

    @Test
    void propagatesNullMessageFailureFromWorker() {
        doThrow(new IllegalArgumentException("Document generation message is required"))
                .when(worker).process(null);

        assertThrows(IllegalArgumentException.class, () -> consumer.consume(null));
        verify(worker).process(null);
    }

    private DocumentGenerationMessage message() {
        return new DocumentGenerationMessage(
                UUID.randomUUID(), 42L, Instant.parse("2026-12-30T00:00:00Z"), Map.of("documentId", "7"));
    }
}
