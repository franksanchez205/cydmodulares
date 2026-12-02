package com.cydmodulares.platform.email.controller;

import com.cydmodulares.platform.email.dto.EmailLogResponse;
import com.cydmodulares.platform.email.dto.EmailRequest;
import com.cydmodulares.platform.email.dto.EmailResponse;
import com.cydmodulares.platform.email.service.EmailService;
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
@RequestMapping("/api/emails")
public class EmailController {

    private final EmailService emailService;

    public EmailController(EmailService emailService) {
        this.emailService = emailService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'ESPECIAL')")
    public ResponseEntity<EmailResponse> enviar(
            @Valid @RequestBody EmailRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(emailService.enviar(request, authentication.getName()));
    }

    @GetMapping("/logs")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'ESPECIAL')")
    public ResponseEntity<List<EmailLogResponse>> historial() {
        return ResponseEntity.ok(emailService.historial());
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> salud() {
        return ResponseEntity.ok(Map.of("status", "ok"));
    }
}
