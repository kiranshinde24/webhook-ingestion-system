package com.example.webhookingestion.event;

import org.springframework.stereotype.Component;

@Component
public class DefaultWebhookEventProcessor implements WebhookEventProcessor {

    @Override
    public void process(WebhookEvent event) {
        // Business processing will be added here without changing the worker lifecycle.
    }
}
