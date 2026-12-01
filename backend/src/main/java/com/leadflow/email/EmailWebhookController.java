package com.leadflow.email;

import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Authenticated provider webhook endpoint for email delivery and bounce events.
 */
@RestController
@RequestMapping("/api/email")
public class EmailWebhookController {

    private final EmailWebhookService webhookService;

    public EmailWebhookController(EmailWebhookService webhookService) {
        this.webhookService = webhookService;
    }

    @PostMapping("/provider-webhook")
    public ResponseEntity<Map<String, Object>> handleWebhook(
            @RequestHeader(value = "X-Webhook-Secret", required = false) String webhookSecret,
            @Valid @RequestBody EmailWebhookRequest request
    ) {
        return ResponseEntity.ok(webhookService.processWebhook(webhookSecret, request));
    }
}
