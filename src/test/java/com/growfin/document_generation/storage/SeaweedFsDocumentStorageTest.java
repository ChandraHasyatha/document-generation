package com.growfin.document_generation.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.HeadBucketRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;

@ExtendWith(MockitoExtension.class)
class SeaweedFsDocumentStorageTest {

    private static final String BUCKET = "document-generation";
    private static final byte[] PDF_BYTES = "%PDF-1.7 sample".getBytes(StandardCharsets.US_ASCII);

    @Mock
    private S3Client s3Client;

    private SeaweedFsDocumentStorage storage;

    @BeforeEach
    void setUp() {
        storage = new SeaweedFsDocumentStorage(s3Client, BUCKET);
    }

    @Test
    void uploadsPdfBytesWithStableObjectKeyAndPdfContentType() throws IOException {
        String key = storage.store(82L, PDF_BYTES);

        ArgumentCaptor<PutObjectRequest> request = ArgumentCaptor.forClass(PutObjectRequest.class);
        ArgumentCaptor<RequestBody> body = ArgumentCaptor.forClass(RequestBody.class);
        verify(s3Client).putObject(request.capture(), body.capture());
        assertThat(key).isEqualTo("documents/82.pdf");
        assertThat(request.getValue().bucket()).isEqualTo(BUCKET);
        assertThat(request.getValue().key()).isEqualTo(key);
        assertThat(request.getValue().contentType()).isEqualTo("application/pdf");
        assertThat(request.getValue().contentLength()).isEqualTo((long) PDF_BYTES.length);
        assertThat(body.getValue().contentType()).isEqualTo("application/octet-stream");
        assertThat(body.getValue().contentStreamProvider().newStream().readAllBytes()).containsExactly(PDF_BYTES);
    }

    @Test
    void readsPdfBytesFromConfiguredBucketAndObjectKey() {
        when(s3Client.getObjectAsBytes(any(GetObjectRequest.class)))
                .thenReturn(ResponseBytes.fromByteArray(GetObjectResponse.builder().build(), PDF_BYTES));

        byte[] loaded = storage.read("documents/82.pdf");

        assertThat(loaded).containsExactly(PDF_BYTES);
        verify(s3Client).getObjectAsBytes(GetObjectRequest.builder().bucket(BUCKET).key("documents/82.pdf").build());
    }

    @Test
    void deletesPdfFromConfiguredBucket() {
        storage.delete("documents/82.pdf");

        verify(s3Client).deleteObject(DeleteObjectRequest.builder().bucket(BUCKET).key("documents/82.pdf").build());
    }

    @Test
    void createsBucketAtStartupOnlyWhenSeaweedFsReportsItMissing() {
        when(s3Client.headBucket(any(HeadBucketRequest.class))).thenThrow(S3Exception.builder().statusCode(404).build());

        storage.ensureBucketExists();

        verify(s3Client).createBucket(CreateBucketRequest.builder().bucket(BUCKET).build());
    }

    @Test
    void acceptsExistingBucketAndWrapsCreationAndConnectionFailures() {
        storage.ensureBucketExists();
        verify(s3Client, never()).createBucket(any(CreateBucketRequest.class));

        when(s3Client.headBucket(any(HeadBucketRequest.class))).thenThrow(S3Exception.builder().statusCode(404).build());
        when(s3Client.createBucket(any(CreateBucketRequest.class))).thenThrow(new IllegalStateException("create failed"));
        assertThatThrownBy(storage::ensureBucketExists).isInstanceOf(DocumentStorageException.class)
                .hasMessageContaining("Could not create SeaweedFS bucket");

        when(s3Client.headBucket(any(HeadBucketRequest.class))).thenThrow(new IllegalStateException("offline"));
        assertThatThrownBy(storage::ensureBucketExists).isInstanceOf(DocumentStorageException.class)
                .hasMessageContaining("Could not verify SeaweedFS bucket");
    }

    @Test
    void doesNotAttemptBucketCreationWhenAuthenticationOrConnectionFails() {
        when(s3Client.headBucket(any(HeadBucketRequest.class))).thenThrow(S3Exception.builder().statusCode(403).build());

        assertThatThrownBy(storage::ensureBucketExists).isInstanceOf(DocumentStorageException.class);

        verify(s3Client, never()).createBucket(any(CreateBucketRequest.class));
    }

    @Test
    void wrapsUploadFailuresAndRejectsInvalidInput() {
        when(s3Client.putObject(any(PutObjectRequest.class), any(software.amazon.awssdk.core.sync.RequestBody.class)))
                .thenThrow(S3Exception.builder().message("access denied").statusCode(403).build());

        assertThatThrownBy(() -> storage.store(82L, PDF_BYTES)).isInstanceOf(DocumentStorageException.class);
        assertThatThrownBy(() -> storage.store(0L, PDF_BYTES)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> storage.store(82L, new byte[0])).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> storage.read("../other.pdf")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void wrapsDownloadAndDeleteFailures() {
        when(s3Client.getObjectAsBytes(any(GetObjectRequest.class)))
                .thenThrow(S3Exception.builder().message("missing object").statusCode(404).build());

        assertThatThrownBy(() -> storage.read("documents/82.pdf"))
                .isInstanceOf(DocumentObjectNotFoundException.class);

        when(s3Client.deleteObject(any(DeleteObjectRequest.class)))
                .thenThrow(S3Exception.builder().message("access denied").statusCode(403).build());
        assertThatThrownBy(() -> storage.delete("documents/82.pdf")).isInstanceOf(DocumentStorageException.class);
    }

    @Test
    void wrapsNonNotFoundDownloadErrorsAndRejectsInvalidDocumentIdsAndKeys() {
        when(s3Client.getObjectAsBytes(any(GetObjectRequest.class)))
                .thenThrow(S3Exception.builder().message("forbidden").statusCode(403).build());
        assertThatThrownBy(() -> storage.read("documents/82.pdf")).isInstanceOf(DocumentStorageException.class);
        assertThatThrownBy(() -> storage.store(null, PDF_BYTES)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> storage.read("documents/0.pdf")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> storage.delete(null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void wrapsUnexpectedRuntimeFailureWhileDownloading() {
        when(s3Client.getObjectAsBytes(any(GetObjectRequest.class))).thenThrow(new IllegalStateException("network down"));
        assertThatThrownBy(() -> storage.read("documents/82.pdf"))
                .isInstanceOf(DocumentStorageException.class)
                .hasMessageContaining("Could not download document object");
    }
}
