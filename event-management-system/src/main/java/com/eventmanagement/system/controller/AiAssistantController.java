package com.eventmanagement.system.controller;

import com.eventmanagement.system.dto.AiAssistantRequest;
import com.eventmanagement.system.dto.AiAssistantResponse;
import com.eventmanagement.system.service.GoogleAiService;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@RequestMapping("/api/ai")
public class AiAssistantController {

    private final GoogleAiService googleAiService;

    public AiAssistantController(GoogleAiService googleAiService) {
        this.googleAiService = googleAiService;
    }

    @PostMapping("/assistant")
    public AiAssistantResponse answer(
            @Valid @RequestBody AiAssistantRequest request,
            Authentication authentication) {
        return googleAiService.answer(authentication.getName(), request.message().trim());
    }

    @PostMapping("/parse-poster")
    public Map<String, Object> parsePoster(@RequestParam("file") MultipartFile file) {
        return googleAiService.parsePoster(file);
    }
}
