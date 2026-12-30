package com.growfin.document_generation.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.growfin.document_generation.entity.DocTemplate;
import com.growfin.document_generation.entity.Document;
import com.growfin.document_generation.entity.DocumentStatus;
import com.growfin.document_generation.entity.TemplateType;
import com.growfin.document_generation.exception.InvalidDocumentQueryException;
import com.growfin.document_generation.repository.DocumentRepository;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

@ExtendWith(MockitoExtension.class)
class DocumentHistoryServiceImplTest {

    @Mock
    private DocumentRepository documentRepository;

    private DocumentHistoryServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new DocumentHistoryServiceImpl(documentRepository);
    }

    @Test
    void mapsPagedHistoryAndRequestsNewestFirstWithFilters() {
        DocTemplate template = new DocTemplate("History", TemplateType.INVOICE, "<p/>", "", "{}");
        template.setId(9L);
        Document document = new Document(template, java.util.Map.of("secret", "not-returned"));
        document.setId(12L);
        document.setCreatedAt(LocalDateTime.of(2026, 1, 2, 3, 4));
        document.setStatus(DocumentStatus.READY);
        PageRequest expected = PageRequest.of(1, 5, Sort.by(Sort.Direction.DESC, "createdAt"));
        when(documentRepository.findHistory(DocumentStatus.READY, 9L, expected))
                .thenReturn(new PageImpl<>(List.of(document), expected, 6));

        var response = service.findHistory(1, 5, DocumentStatus.READY, 9L);

        verify(documentRepository).findHistory(DocumentStatus.READY, 9L, expected);
        assertEquals(1, response.currentPage());
        assertEquals(5, response.pageSize());
        assertEquals(6, response.totalElements());
        assertEquals(2, response.totalPages());
        assertEquals(9L, response.content().getFirst().templateId());
        assertEquals(DocumentStatus.READY, response.content().getFirst().status());
    }

    @Test
    void rejectsInvalidPagingAndTemplateValuesBeforeRepositoryCall() {
        assertThrows(InvalidDocumentQueryException.class,
                () -> service.findHistory(-1, 10, null, null));
        assertThrows(InvalidDocumentQueryException.class,
                () -> service.findHistory(0, 0, null, null));
        assertThrows(InvalidDocumentQueryException.class,
                () -> service.findHistory(0, 101, null, null));
        assertThrows(InvalidDocumentQueryException.class,
                () -> service.findHistory(0, 10, null, 0L));
    }
}
