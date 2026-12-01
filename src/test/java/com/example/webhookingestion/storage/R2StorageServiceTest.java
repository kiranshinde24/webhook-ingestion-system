package com.example.webhookingestion.storage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class R2StorageServiceTest {

    @Mock
    private S3Client s3Client;

    @Test
    void uploadsPayloadWithDeterministicKeyAndMetadata() {
        R2StorageService service = new R2StorageService(s3Client, "webhook-payloads");
        byte[] payload = "payload".getBytes();

        String objectKey = service.upload(42L, "stripe/payments", "abc123", payload, "application/json");

        assertThat(objectKey).isEqualTo("webhooks/stripe_payments/42/abc123");

        ArgumentCaptor<PutObjectRequest> request = ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(s3Client).putObject(request.capture(), any(RequestBody.class));
        assertThat(request.getValue().bucket()).isEqualTo("webhook-payloads");
        assertThat(request.getValue().key()).isEqualTo(objectKey);
        assertThat(request.getValue().contentType()).isEqualTo("application/json");
        assertThat(request.getValue().contentLength()).isEqualTo((long) payload.length);
    }
}
