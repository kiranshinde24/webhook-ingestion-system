package com.example.webhookingestion.event;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(WebhookController.class)
class WebhookControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private EventIngestionService ingestionService;

    @Test
    void returnsAcceptedForNewEvent() throws Exception {
        WebhookEvent event = new WebhookEvent("stripe", "evt_1");
        event.setStatus(EventStatus.RECEIVED);
        when(ingestionService.ingest(anyString(), anyString(), any(byte[].class), nullable(String.class), nullable(String.class)))
                .thenReturn(new EventIngestionService.IngestionResult(event, false));

        mockMvc.perform(post("/webhooks/stripe")
                        .header("Idempotency-Key", "evt_1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ok\":true}"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.duplicate").value(false))
                .andExpect(jsonPath("$.status").value("RECEIVED"));
    }

    @Test
    void returnsConflictForDifferentPayload() throws Exception {
        when(ingestionService.ingest(anyString(), anyString(), any(byte[].class), nullable(String.class), nullable(String.class)))
                .thenThrow(new IdempotencyConflictException());

        mockMvc.perform(post("/webhooks/stripe")
                        .header("Idempotency-Key", "evt_1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"changed\":true}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("idempotency_conflict"));
    }
}
