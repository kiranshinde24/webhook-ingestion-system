package com.example.webhookingestion.storage;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

@Service
@ConditionalOnProperty(name = "app.storage.provider", havingValue = "r2")
public class R2StorageService implements PayloadStorageService {

    private final S3Client s3Client;
    private final String bucket;

    public R2StorageService(S3Client s3Client, @Value("${r2.bucket}") String bucket) {
        this.s3Client = s3Client;
        this.bucket = bucket;
    }

    @Override
    public String upload(
            Long eventId,
            String source,
            String payloadChecksum,
            byte[] payload,
            String contentType
    ) {
        String objectKey = "webhooks/" + safeSegment(source) + "/" + eventId + "/" + payloadChecksum;

        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(bucket)
                .key(objectKey)
                .contentType(contentType)
                .contentLength((long) payload.length)
                .build();

        s3Client.putObject(request, RequestBody.fromBytes(payload));
        return objectKey;
    }

    private String safeSegment(String value) {
        return value.replaceAll("[^A-Za-z0-9._-]", "_");
    }
}
