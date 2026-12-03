package com.cydmodulares.platform.ai.controller;

import com.cydmodulares.platform.ai.chat.dto.ChatRequest;
import com.cydmodulares.platform.ai.chat.dto.ChatResponse;
import com.cydmodulares.platform.ai.model.AiQueryLog;
import com.cydmodulares.platform.ai.repository.AiQueryLogRepository;
import com.cydmodulares.platform.ai.service.AssistantService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/agente")
public class AssistantController {

    private final AssistantService assistantService;
    private final AiQueryLogRepository logRepository;

    public AssistantController(AssistantService assistantService, AiQueryLogRepository logRepository) {
        this.assistantService = assistantService;
        this.logRepository = logRepository;
    }

    @PostMapping("/chat")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'ESPECIAL', 'VENDEDOR')")
    public ResponseEntity<ChatResponse> chat(
            @Valid @RequestBody ChatRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(assistantService.responder(request, authentication));
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> salud() {
        return ResponseEntity.ok(Map.of("status", "ok"));
    }

    @GetMapping("/logs")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public ResponseEntity<List<AiQueryLog>> historial() {
        return ResponseEntity.ok(logRepository.findTop50ByOrderByFechaCreacionDesc());
    }
}
