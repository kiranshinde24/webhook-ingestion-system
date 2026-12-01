package com.example.webhookingestion.event;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/webhooks")
public class WebhookController {

    private final EventIngestionService ingestionService;

    public WebhookController(EventIngestionService ingestionService) {
        this.ingestionService = ingestionService;
    }

    @PostMapping("/{source}")
    public ResponseEntity<WebhookReceipt> receive(
            @PathVariable String source,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @RequestHeader(value = "Content-Type", required = false) String contentType,
            @RequestHeader(value = "X-Event-Id", required = false) String providerEventId,
            @RequestBody byte[] payload
    ) {
        EventIngestionService.IngestionResult result = ingestionService.ingest(
                source,
                idempotencyKey,
                payload,
                contentType,
                providerEventId
        );

        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(WebhookReceipt.from(result));
    }

    @ExceptionHandler(IdempotencyConflictException.class)
    ResponseEntity<ErrorResponse> handleIdempotencyConflict(IdempotencyConflictException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ErrorResponse("idempotency_conflict", exception.getMessage()));
    }

    @ExceptionHandler(PayloadUploadException.class)
    ResponseEntity<ErrorResponse> handlePayloadUploadFailure(PayloadUploadException exception) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(new ErrorResponse("payload_upload_failed", exception.getMessage()));
    }

    public record WebhookReceipt(
            String source,
            String idempotencyKey,
            EventStatus status,
            boolean duplicate
    ) {
        static WebhookReceipt from(EventIngestionService.IngestionResult result) {
            WebhookEvent event = result.event();
            return new WebhookReceipt(
                    event.getSource(),
                    event.getIdempotencyKey(),
                    event.getStatus(),
                    result.duplicate()
            );
        }
    }

    public record ErrorResponse(String code, String message) {
    }
}
