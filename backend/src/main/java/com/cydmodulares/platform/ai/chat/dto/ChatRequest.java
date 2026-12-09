package com.cydmodulares.platform.ai.chat.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public record ChatRequest(
        @NotBlank @Size(max = 1000) String message,
        @Valid @Size(max = 10) List<MensajeHistorial> historial,
        Boolean buscarWeb
) {
    public ChatRequest(String message, List<MensajeHistorial> historial) {
        this(message, historial, null);
    }

    public boolean solicitarWeb() {
        return Boolean.TRUE.equals(buscarWeb);
    }

    public record MensajeHistorial(
            @NotBlank @Size(max = 20) String role,
            @NotBlank @Size(max = 2000) String content
    ) {
    }
}
