package com.example.webhookingestion.storage;

public interface PayloadStorageService {

    String upload(
            Long eventId,
            String source,
            String payloadChecksum,
            byte[] payload,
            String contentType
    );
}
