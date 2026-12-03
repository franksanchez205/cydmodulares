package com.cydmodulares.platform.email.service;

import com.cydmodulares.platform.shared.error.EmailProviderException;
import com.sendgrid.Method;
import com.sendgrid.Request;
import com.sendgrid.Response;
import com.sendgrid.SendGrid;
import com.sendgrid.helpers.mail.Mail;
import com.sendgrid.helpers.mail.objects.Attachments;
import com.sendgrid.helpers.mail.objects.Content;
import com.sendgrid.helpers.mail.objects.Email;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class SendGridEmailSender implements EmailSender {

    private final String apiKey;
    private final String remitente;
    private final String nombreRemitente;

    public SendGridEmailSender(
            @Value("${app.email.sendgrid.api-key:}") String apiKey,
            @Value("${app.email.sendgrid.from:}") String remitente,
            @Value("${app.email.sendgrid.from-name:CYD Modulares}") String nombreRemitente
    ) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.remitente = remitente == null ? "" : remitente.trim();
        this.nombreRemitente = nombreRemitente;
    }

    @Override
    public String enviar(MensajeEmail mensaje) {
        if (!configurado()) {
            throw new EmailProviderException("SendGrid no está configurado");
        }

        Email from = new Email(remitente);
        from.setName(nombreRemitente);
        Email to = new Email(mensaje.destinatario(), mensaje.nombreDestinatario());
        Content content = new Content("text/html", mensaje.contenido());
        Mail mail = new Mail(from, mensaje.asunto(), to, content);
        for (EmailSender.Adjunto adjunto : mensaje.adjuntos()) {
            mail.addAttachments(new Attachments.Builder(adjunto.nombreArchivo(), adjunto.contenidoBase64())
                    .withType(adjunto.tipoContenido())
                    .withDisposition("attachment")
                    .build());
        }

        Request request = new Request();
        try {
            request.setMethod(Method.POST);
            request.setEndpoint("mail/send");
            request.setBody(mail.build());

            Response response = new SendGrid(apiKey).api(request);
            if (response.getStatusCode() < 200 || response.getStatusCode() >= 300) {
                throw new EmailProviderException(
                        "SendGrid rechazó el envío (HTTP " + response.getStatusCode() + ")");
            }
            String id = response.getHeaders().getOrDefault("X-Message-Id", null);
            return id == null ? "aceptado" : id;
        } catch (IOException ex) {
            throw new EmailProviderException("No se pudo contactar a SendGrid", ex);
        }
    }

    @Override
    public boolean configurado() {
        return !apiKey.isBlank() && !remitente.isBlank();
    }
}
