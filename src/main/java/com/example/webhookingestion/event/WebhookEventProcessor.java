package com.example.webhookingestion.event;

@FunctionalInterface
public interface WebhookEventProcessor {

    void process(WebhookEvent event);
}
