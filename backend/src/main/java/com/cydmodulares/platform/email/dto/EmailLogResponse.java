package com.cydmodulares.platform.email.dto;

import com.cydmodulares.platform.email.model.EmailLog;

import java.time.LocalDateTime;

public record EmailLogResponse(
        Long id,
        String to,
        String toName,
        String subject,
        String status,
        String providerId,
        String error,
        String createdBy,
        LocalDateTime createdAt
) {

    public static EmailLogResponse from(EmailLog log) {
        return new EmailLogResponse(
                log.getId(),
                log.getDestinatario(),
                log.getNombreDestinatario(),
                log.getAsunto(),
                log.getEstado().name(),
                log.getProveedorId(),
                log.getError(),
                log.getCreadoPor(),
                log.getFechaCreacion()
        );
    }
}
