package com.cydmodulares.platform.email.service;

import java.util.List;

public interface EmailSender {

    String enviar(MensajeEmail mensaje);

    boolean configurado();

    record MensajeEmail(
            String destinatario,
            String nombreDestinatario,
            String asunto,
            String contenido,
            List<Adjunto> adjuntos
    ) {
        public MensajeEmail(String destinatario, String nombreDestinatario, String asunto, String contenido) {
            this(destinatario, nombreDestinatario, asunto, contenido, List.of());
        }
    }

    record Adjunto(String nombreArchivo, String tipoContenido, String contenidoBase64) {
    }
}
