package com.cydmodulares.platform.auth.reset.controller;

import com.cydmodulares.platform.auth.reset.dto.PasswordResetConfirmRequest;
import com.cydmodulares.platform.auth.reset.dto.PasswordResetRequest;
import com.cydmodulares.platform.auth.reset.service.PasswordResetService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/auth/password-reset")
public class PasswordResetController {

    private static final String MENSAJE_GENERICO =
            "Si el correo está registrado, recibirás un enlace en unos minutos.";

    private final PasswordResetService service;

    public PasswordResetController(PasswordResetService service) {
        this.service = service;
    }

    @PostMapping("/request")
    public ResponseEntity<Map<String, String>> solicitar(
            @Valid @RequestBody PasswordResetRequest request,
            HttpServletRequest httpRequest
    ) {
        service.solicitar(request.email(), httpRequest.getRemoteAddr());
        return ResponseEntity.accepted().body(Map.of("message", MENSAJE_GENERICO));
    }

    @PostMapping("/confirm")
    public ResponseEntity<Void> confirmar(@Valid @RequestBody PasswordResetConfirmRequest request) {
        service.confirmar(request.token(), request.password());
        return ResponseEntity.noContent().build();
    }
}
