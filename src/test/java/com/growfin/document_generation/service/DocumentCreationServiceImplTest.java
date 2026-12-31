package com.growfin.document_generation.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.growfin.document_generation.dto.CreateDocumentRequest;
import com.growfin.document_generation.dto.DocumentCreationResponse;
import com.growfin.document_generation.entity.DocTemplate;
import com.growfin.document_generation.entity.DocTemplateVersion;
import com.growfin.document_generation.entity.Document;
import com.growfin.document_generation.entity.DocumentStatus;
import com.growfin.document_generation.entity.TemplateType;
import com.growfin.document_generation.exception.DocumentGenerationPublishException;
import com.growfin.document_generation.exception.DocumentQueueException;
import com.growfin.document_generation.exception.TemplateNotFoundException;
import com.growfin.document_generation.exception.TemplateValidationException;
import com.growfin.document_generation.repository.DocTemplateRepository;
import com.growfin.document_generation.repository.DocumentRepository;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpException;

@ExtendWith(MockitoExtension.class)
class DocumentCreationServiceImplTest {

    @Mock
    private DocTemplateRepository templateRepository;

    @Mock
    private DocumentRepository documentRepository;

    @Mock
    private DocumentGenerationProducer documentGenerationProducer;

    @Mock
    private TemplateVersionService templateVersionService;

    @Mock
    private TemplateValidationService templateValidationService;

    private DocumentCreationServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new DocumentCreationServiceImpl(
                templateRepository, documentRepository, documentGenerationProducer, templateVersionService,
                templateValidationService);
    }

    @Test
    void persistsQueuedDocumentThenPublishesOnceWithPersistedId() {
        DocTemplate template = template(8L);
        Map<String, Object> data = Map.of("number", "INV-8");
        DocTemplateVersion version = version(template);
        when(templateRepository.findById(8L)).thenReturn(Optional.of(template));
        when(templateVersionService.getCurrentVersion(template)).thenReturn(version);
        when(documentRepository.saveAndFlush(any(Document.class))).thenAnswer(invocation -> {
            Document saved = invocation.getArgument(0);
            if (saved.getId() == null) {
                saved.setId(41L);
            }
            return saved;
        });

        DocumentCreationResponse response = service.createDocument(new CreateDocumentRequest(8L, data));

        assertEquals(41L, response.id());
        assertEquals(DocumentStatus.QUEUED, response.status());
        ArgumentCaptor<Document> documentCaptor = ArgumentCaptor.forClass(Document.class);
        verify(documentRepository).saveAndFlush(documentCaptor.capture());
        assertEquals(template, documentCaptor.getValue().getTemplate());
        assertEquals(data, documentCaptor.getValue().getRequestData());
        assertEquals(version, documentCaptor.getValue().getTemplateVersion());
        assertEquals(1, documentCaptor.getValue().getTemplateSnapshot().get("versionNumber"));
        assertEquals("<p>{{number}}</p>", documentCaptor.getValue().getTemplateSnapshot().get("html"));
        assertEquals(DocumentStatus.QUEUED, documentCaptor.getValue().getStatus());
        verify(documentGenerationProducer).publish(8L, Map.of("documentId", "41"));
    }

    @Test
    void missingTemplateDoesNotPersistOrPublish() {
        when(templateRepository.findById(404L)).thenReturn(Optional.empty());

        assertThrows(TemplateNotFoundException.class,
                () -> service.createDocument(new CreateDocumentRequest(404L, Map.of("x", 1))));

        verify(documentRepository, never()).saveAndFlush(any(Document.class));
        verify(documentGenerationProducer, never()).publish(any(), any());
    }

    @Test
    void invalidDocumentDataIsRejectedBeforePersistenceOrPublishing() {
        DocTemplate template = template(8L);
        when(templateRepository.findById(8L)).thenReturn(Optional.of(template));
        when(templateVersionService.getCurrentVersion(template)).thenReturn(version(template));
        org.mockito.Mockito.doThrow(new TemplateValidationException(
                "Template data is missing required placeholder(s): number",
                Map.of("placeholders.number", "Required value is missing: number")))
                .when(templateValidationService).validate(any(), any(Map.class), eq(TemplateType.INVOICE));

        assertThrows(TemplateValidationException.class,
                () -> service.createDocument(new CreateDocumentRequest(8L, Map.of("other", "value"))));

        verify(documentRepository, never()).saveAndFlush(any(Document.class));
        verify(documentGenerationProducer, never()).publish(any(), any());
    }

    @Test
    void publishFailureMarksPersistedDocumentFailedAndReportsServiceUnavailableFailure() {
        DocTemplate template = template(8L);
        when(templateVersionService.getCurrentVersion(template)).thenReturn(version(template));
        when(templateRepository.findById(8L)).thenReturn(Optional.of(template));
        when(documentRepository.saveAndFlush(any(Document.class))).thenAnswer(invocation -> {
            Document saved = invocation.getArgument(0);
            if (saved.getId() == null) {
                saved.setId(41L);
            }
            return saved;
        });
        DocumentGenerationPublishException publishFailure = new DocumentGenerationPublishException(
                UUID.randomUUID(), new AmqpException("broker unavailable"));
        org.mockito.Mockito.doThrow(publishFailure)
                .when(documentGenerationProducer).publish(eq(8L), eq(Map.of("documentId", "41")));

        DocumentQueueException exception = assertThrows(DocumentQueueException.class,
                () -> service.createDocument(new CreateDocumentRequest(8L, Map.of("x", 1))));

        assertTrue(exception.getMessage().contains("41"));
        assertEquals(false, exception.isStatusUpdateFailed());
        ArgumentCaptor<Document> documentCaptor = ArgumentCaptor.forClass(Document.class);
        verify(documentRepository, org.mockito.Mockito.times(2)).saveAndFlush(documentCaptor.capture());
        Document failed = documentCaptor.getAllValues().get(1);
        assertEquals(DocumentStatus.FAILED, failed.getStatus());
        assertTrue(failed.getLastError().contains("Failed to publish"));
        assertTrue(failed.getFinishedAt() != null);
    }

    @Test
    void reportsWhenPublishFailureCouldNotBePersistedAsFailed() {
        DocTemplate template = template(8L);
        when(templateVersionService.getCurrentVersion(template)).thenReturn(version(template));
        when(templateRepository.findById(8L)).thenReturn(Optional.of(template));
        when(documentRepository.saveAndFlush(any(Document.class))).thenAnswer(invocation -> {
            Document saved = invocation.getArgument(0);
            saved.setId(41L);
            return saved;
        }).thenThrow(new IllegalStateException("database unavailable while marking failure"));
        org.mockito.Mockito.doThrow(new DocumentGenerationPublishException(
                        UUID.randomUUID(), new AmqpException("broker unavailable")))
                .when(documentGenerationProducer).publish(eq(8L), eq(Map.of("documentId", "41")));

        DocumentQueueException exception = assertThrows(DocumentQueueException.class,
                () -> service.createDocument(new CreateDocumentRequest(8L, Map.of("x", 1))));

        assertEquals(true, exception.isStatusUpdateFailed());
        assertTrue(exception.getMessage().contains("failure status could not be saved"));
        assertEquals(1, exception.getCause().getSuppressed().length);
    }

    @Test
    void persistenceFailurePreventsMessagePublishing() {
        DocTemplate template = template(8L);
        when(templateVersionService.getCurrentVersion(template)).thenReturn(version(template));
        when(templateRepository.findById(8L)).thenReturn(Optional.of(template));
        when(documentRepository.saveAndFlush(any(Document.class)))
                .thenThrow(new IllegalStateException("database unavailable"));

        assertThrows(IllegalStateException.class,
                () -> service.createDocument(new CreateDocumentRequest(8L, Map.of("x", 1))));

        verify(documentGenerationProducer, never()).publish(any(), any());
    }

    private DocTemplate template(Long id) {
        DocTemplate template = new DocTemplate("Invoice", TemplateType.INVOICE, "<p>{{number}}</p>", "", "{}");
        template.setId(id);
        return template;
    }

    private DocTemplateVersion version(DocTemplate template) {
        return new DocTemplateVersion(template, 1, template.getName(), template.getType(),
                template.getHtml(), template.getCss(), template.getSampleData());
    }
}
