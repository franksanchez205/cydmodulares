package com.cydmodulares.platform.email.service;

public interface EmailSender {

    String enviar(MensajeEmail mensaje);

    boolean configurado();

    record MensajeEmail(String destinatario, String nombreDestinatario, String asunto, String contenido) {
    }
}
