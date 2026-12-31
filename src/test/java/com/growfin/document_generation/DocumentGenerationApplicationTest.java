package com.growfin.document_generation;

import static org.mockito.Mockito.*;

import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.boot.SpringApplication;

class DocumentGenerationApplicationTest {
    @Test
    void mainDelegatesToSpringApplication() {
        String[] args = {"--spring.main.web-application-type=none"};
        try (MockedStatic<SpringApplication> spring = mockStatic(SpringApplication.class)) {
            DocumentGenerationApplication.main(args);
            spring.verify(() -> SpringApplication.run(DocumentGenerationApplication.class, args));
        }
    }
}
