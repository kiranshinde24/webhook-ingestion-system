package com.example.webhookingestion.event;

public class PayloadUploadException extends RuntimeException {

    public PayloadUploadException(Throwable cause) {
        super("The webhook payload could not be uploaded", cause);
    }
}
