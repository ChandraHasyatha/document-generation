package com.growfin.document_generation.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.growfin.document_generation.storage.DocumentStorageException;
import com.growfin.document_generation.storage.SeaweedFsDocumentStorage;
import java.net.URI;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadBucketRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;

/** Opt-in test: set SEAWEEDFS_INTEGRATION_TEST=true and the storage environment variables. */
@EnabledIfEnvironmentVariable(named = "SEAWEEDFS_INTEGRATION_TEST", matches = "true")
class SeaweedFsStorageIntegrationTest {

    @Test
    void uploadsReadsAndDeletesObjectOnRunningSeaweedFs() {
        String endpoint = requiredEnvironment("SEAWEEDFS_ENDPOINT");
        String accessKey = requiredEnvironment("SEAWEEDFS_ACCESS_KEY_ID");
        String secretKey = requiredEnvironment("SEAWEEDFS_SECRET_ACCESS_KEY");
        String region = environmentOrDefault("SEAWEEDFS_REGION", "us-east-1");
        String bucket = environmentOrDefault("SEAWEEDFS_BUCKET", "document-generation");
        long documentId = ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE);

        try (S3Client client = S3Client.builder()
                .endpointOverride(URI.create(endpoint))
                .region(Region.of(region))
                .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create(accessKey, secretKey)))
                .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build())
                .build()) {
            SeaweedFsDocumentStorage storage = new SeaweedFsDocumentStorage(client, bucket);
            storage.ensureBucketExists();
            client.headBucket(HeadBucketRequest.builder().bucket(bucket).build());
            byte[] expected = new FlyingSaucerPdfRenderer().renderToPdf(
                    "<html><head><title>SeaweedFS storage check</title></head>"
                            + "<body><h1>Live SeaweedFS upload check</h1></body></html>");
            assertThat(expected).startsWith((byte) '%', (byte) 'P', (byte) 'D', (byte) 'F', (byte) '-');

            String key = storage.store(documentId, expected);
            try {
                assertThat(key).isEqualTo("documents/" + documentId + ".pdf");
                assertThat(storage.read(key)).containsExactly(expected);
                var metadata = client.headObject(HeadObjectRequest.builder().bucket(bucket).key(key).build());
                assertThat(metadata.contentType()).isEqualTo("application/pdf");
                assertThat(metadata.contentLength()).isEqualTo((long) expected.length);
            } finally {
                storage.delete(key);
            }
            assertThatThrownBy(() -> storage.read(key))
                    .isInstanceOfSatisfying(DocumentStorageException.class, exception ->
                            assertThat(exception.getCause()).isInstanceOfSatisfying(S3Exception.class, missingObject ->
                                    assertThat(missingObject.statusCode()).isEqualTo(404)));
        }
    }

    private String requiredEnvironment(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Set " + name + " for the opt-in SeaweedFS integration test");
        }
        return value;
    }

    private String environmentOrDefault(String name, String defaultValue) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? defaultValue : value;
    }
}
