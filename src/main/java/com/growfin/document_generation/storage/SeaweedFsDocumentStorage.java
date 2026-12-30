package com.growfin.document_generation.storage;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadBucketRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.core.sync.RequestBody;

/** S3-compatible SeaweedFS adapter with a deterministic key per document. */
@Component
@Profile("seaweedfs")
public class SeaweedFsDocumentStorage implements DocumentStorage {

    private final S3Client s3Client;
    private final String bucket;

    public SeaweedFsDocumentStorage(
            S3Client s3Client,
            @Value("${document.storage.s3.bucket}") String bucket) {
        this.s3Client = s3Client;
        this.bucket = bucket;
    }

    @PostConstruct
    public void ensureBucketExists() {
        try {
            s3Client.headBucket(HeadBucketRequest.builder().bucket(bucket).build());
        } catch (S3Exception missingBucket) {
            if (missingBucket.statusCode() != 404) {
                throw new DocumentStorageException("Could not verify SeaweedFS bucket " + bucket, missingBucket);
            }
            try {
                s3Client.createBucket(CreateBucketRequest.builder().bucket(bucket).build());
            } catch (RuntimeException creationFailure) {
                throw new DocumentStorageException("Could not create SeaweedFS bucket " + bucket, creationFailure);
            }
        } catch (RuntimeException connectionFailure) {
            throw new DocumentStorageException("Could not verify SeaweedFS bucket " + bucket, connectionFailure);
        }
    }

    @Override
    public String store(Long documentId, byte[] pdfBytes) {
        validateDocumentId(documentId);
        if (pdfBytes == null || pdfBytes.length == 0) {
            throw new IllegalArgumentException("PDF content must not be empty");
        }

        String key = objectKey(documentId);
        try {
            s3Client.putObject(
                    PutObjectRequest.builder()
                            .bucket(bucket)
                            .key(key)
                            .contentType("application/pdf")
                            .contentLength((long) pdfBytes.length)
                            .build(),
                    RequestBody.fromBytes(pdfBytes));
            return key;
        } catch (RuntimeException exception) {
            throw new DocumentStorageException("Could not upload PDF for document " + documentId, exception);
        }
    }

    @Override
    public byte[] read(String fileKey) {
        validateFileKey(fileKey);
        try {
            return s3Client.getObjectAsBytes(GetObjectRequest.builder().bucket(bucket).key(fileKey).build())
                    .asByteArray();
        } catch (S3Exception exception) {
            if (exception.statusCode() == 404) {
                throw new DocumentObjectNotFoundException(fileKey, exception);
            }
            throw new DocumentStorageException("Could not download document object " + fileKey, exception);
        } catch (RuntimeException exception) {
            throw new DocumentStorageException("Could not download document object " + fileKey, exception);
        }
    }

    @Override
    public void delete(String fileKey) {
        validateFileKey(fileKey);
        try {
            s3Client.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(fileKey).build());
        } catch (RuntimeException exception) {
            throw new DocumentStorageException("Could not delete document object " + fileKey, exception);
        }
    }

    private String objectKey(Long documentId) {
        return "documents/" + documentId + ".pdf";
    }

    private void validateDocumentId(Long documentId) {
        if (documentId == null || documentId <= 0) {
            throw new IllegalArgumentException("documentId must be a positive value");
        }
    }

    private void validateFileKey(String fileKey) {
        if (fileKey == null || !fileKey.matches("documents/[1-9][0-9]*\\.pdf")) {
            throw new IllegalArgumentException("fileKey must be a document PDF key");
        }
    }
}
