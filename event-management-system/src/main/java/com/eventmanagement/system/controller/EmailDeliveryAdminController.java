package com.eventmanagement.system.controller;

import com.eventmanagement.system.dto.EmailDeliveryResponse;
import com.eventmanagement.system.service.EmailDeliveryWorker;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/email-deliveries")
public class EmailDeliveryAdminController {
    private final EmailDeliveryWorker worker;
    public EmailDeliveryAdminController(EmailDeliveryWorker worker) { this.worker = worker; }

    @GetMapping
    public List<EmailDeliveryResponse> recent() { return worker.recent(); }

    @PostMapping("/{id}/retry")
    public Map<String, String> retry(@PathVariable Long id) {
        worker.retry(id);
        return Map.of("message", "Email delivery queued for retry.");
    }
}
