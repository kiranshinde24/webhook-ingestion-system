package com.example.webhookingestion.storage;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

@Service
@ConditionalOnProperty(
        name = "app.storage.provider",
        havingValue = "local",
        matchIfMissing = true
)
public class LocalStorageService implements PayloadStorageService {

    private final Path rootDirectory;

    public LocalStorageService(@Value("${local-storage.directory:payloads}") String directory) {
        this.rootDirectory = Path.of(directory).toAbsolutePath().normalize();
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
        Path payloadPath = rootDirectory.resolve(objectKey).normalize();

        if (!payloadPath.startsWith(rootDirectory)) {
            throw new IllegalArgumentException("Payload path escapes the local storage directory");
        }

        try {
            Files.createDirectories(payloadPath.getParent());
            Files.write(
                    payloadPath,
                    payload,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.TRUNCATE_EXISTING,
                    StandardOpenOption.WRITE
            );
            return objectKey;
        } catch (IOException exception) {
            throw new PayloadStorageException("The local payload could not be stored", exception);
        }
    }

    private String safeSegment(String value) {
        return value.replaceAll("[^A-Za-z0-9._-]", "_");
    }
}
