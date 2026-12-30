package com.growfin.document_generation.integration;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.growfin.document_generation.entity.DocTemplate;
import com.growfin.document_generation.entity.Document;
import com.growfin.document_generation.entity.DocumentStatus;
import com.growfin.document_generation.entity.TemplateType;
import com.growfin.document_generation.repository.DocTemplateRepository;
import com.growfin.document_generation.repository.DocumentRepository;
import java.time.LocalDateTime;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.test.context.support.WithMockUser;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:document_history_controller_test;DB_CLOSE_DELAY=-1;MODE=MySQL",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.rabbitmq.listener.simple.auto-startup=false"
})
@ActiveProfiles("local-storage")
@AutoConfigureMockMvc
@WithMockUser
class DocumentHistoryControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DocumentRepository documentRepository;

    @Autowired
    private DocTemplateRepository templateRepository;

    private DocTemplate firstTemplate;
    private DocTemplate secondTemplate;

    @BeforeEach
    void setUp() {
        documentRepository.deleteAll();
        templateRepository.deleteAll();
        firstTemplate = templateRepository.saveAndFlush(
                new DocTemplate("History API one", TemplateType.INVOICE, "<p/>", "", "{}"));
        secondTemplate = templateRepository.saveAndFlush(
                new DocTemplate("History API two", TemplateType.INVOICE, "<p/>", "", "{}"));
        save(firstTemplate, DocumentStatus.READY, LocalDateTime.of(2026, 1, 1, 10, 0));
        save(firstTemplate, DocumentStatus.QUEUED, LocalDateTime.of(2026, 1, 3, 10, 0));
        save(secondTemplate, DocumentStatus.FAILED, LocalDateTime.of(2026, 1, 2, 10, 0));
        documentRepository.flush();
    }

    @Test
    void returnsNewestFirstPaginationAndDoesNotExposeRequestData() throws Exception {
        mockMvc.perform(get("/api/documents").param("page", "0").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].status").value("QUEUED"))
                .andExpect(jsonPath("$.content[1].status").value("FAILED"))
                .andExpect(jsonPath("$.content[0].templateId").value(firstTemplate.getId()))
                .andExpect(jsonPath("$.content[0].requestData").doesNotExist())
                .andExpect(jsonPath("$.currentPage").value(0))
                .andExpect(jsonPath("$.pageSize").value(2))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));
    }

    @Test
    void filtersByStatusAndTemplateAndReturnsEmptyResults() throws Exception {
        mockMvc.perform(get("/api/documents")
                        .param("status", "READY")
                        .param("templateId", firstTemplate.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].status").value("READY"));

        mockMvc.perform(get("/api/documents").param("status", "RENDERING").param("templateId", "99999"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.totalPages").value(0));
    }

    @Test
    void rejectsInvalidPageSizeStatusAndTemplateId() throws Exception {
        mockMvc.perform(get("/api/documents").param("page", "-1"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/documents").param("size", "0"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/documents").param("size", "101"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/documents").param("status", "UNKNOWN"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/documents").param("templateId", "0"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/documents").param("page", "abc"))
                .andExpect(status().isBadRequest());
    }

    private void save(DocTemplate template, DocumentStatus status, LocalDateTime createdAt) {
        Document document = new Document(template, Map.of("private", "input"));
        document.setStatus(status);
        document.setCreatedAt(createdAt);
        documentRepository.save(document);
    }
}
