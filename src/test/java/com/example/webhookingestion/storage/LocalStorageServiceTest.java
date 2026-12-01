package com.example.webhookingestion.storage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class LocalStorageServiceTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    void writesPayloadUnderConfiguredDirectory() throws Exception {
        LocalStorageService service = new LocalStorageService(temporaryDirectory.toString());
        byte[] payload = "local payload".getBytes(StandardCharsets.UTF_8);

        String objectKey = service.upload(7L, "stripe/payments", "checksum-1", payload, "application/json");

        Path storedFile = temporaryDirectory.resolve(objectKey);
        assertThat(objectKey).isEqualTo("webhooks/stripe_payments/7/checksum-1");
        assertThat(Files.readAllBytes(storedFile)).isEqualTo(payload);
    }
}
