package com.cydmodulares.platform.email.service;

import com.cydmodulares.platform.email.dto.EmailLogResponse;
import com.cydmodulares.platform.email.dto.EmailRequest;
import com.cydmodulares.platform.email.dto.EmailResponse;
import com.cydmodulares.platform.email.model.EmailLog;
import com.cydmodulares.platform.email.repository.EmailLogRepository;
import com.cydmodulares.platform.shared.error.EmailProviderException;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class EmailService {

    private final EmailSender sender;
    private final EmailLogRepository logRepository;
    private final HtmlSanitizerService sanitizer;

    public EmailService(EmailSender sender, EmailLogRepository logRepository, HtmlSanitizerService sanitizer) {
        this.sender = sender;
        this.logRepository = logRepository;
        this.sanitizer = sanitizer;
    }

    public EmailResponse enviar(EmailRequest request, String creadoPor) {
        return enviar(request, List.of(), creadoPor);
    }

    public EmailResponse enviar(EmailRequest request, List<EmailSender.Adjunto> adjuntos, String creadoPor) {
        String contenido = sanitizer.sanitizar(request.message());
        EmailSender.MensajeEmail mensaje = new EmailSender.MensajeEmail(
                request.to().trim(),
                request.toName().trim(),
                request.subject().trim(),
                contenido,
                adjuntos == null ? List.of() : List.copyOf(adjuntos)
        );

        try {
            String proveedorId = sender.enviar(mensaje);
            logRepository.save(EmailLog.enviado(
                    mensaje.destinatario(),
                    mensaje.nombreDestinatario(),
                    mensaje.asunto(),
                    proveedorId,
                    creadoPor
            ));
            return new EmailResponse(true, "Correo enviado correctamente");
        } catch (EmailProviderException ex) {
            logRepository.save(EmailLog.fallido(
                    mensaje.destinatario(),
                    mensaje.nombreDestinatario(),
                    mensaje.asunto(),
                    recortar(ex.getMessage()),
                    creadoPor
            ));
            throw ex;
        }
    }

    public List<EmailLogResponse> historial() {
        return logRepository.findTop100ByOrderByFechaCreacionDesc().stream()
                .map(EmailLogResponse::from)
                .toList();
    }

    public boolean proveedorConfigurado() {
        return sender.configurado();
    }

    private String recortar(String mensaje) {
        if (mensaje == null) {
            return "Error desconocido del proveedor";
        }
        return mensaje.length() <= 500 ? mensaje : mensaje.substring(0, 500);
    }
}
