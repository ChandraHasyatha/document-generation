package com.growfin.document_generation.config;

import static org.junit.jupiter.api.Assertions.*;

import java.net.URI;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.s3.S3Client;

class SeaweedFsStorageConfigTest {
    @Test
    void buildsS3ClientFromSuppliedEndpointAndCredentials() {
        S3Client client = new SeaweedFsStorageConfig().seaweedFsS3Client(
                "http://localhost:8333", "test-access", "test-secret", "us-east-1");
        try {
            assertEquals(URI.create("http://localhost:8333"), client.serviceClientConfiguration().endpointOverride().orElseThrow());
        } finally {
            client.close();
        }
    }
}
