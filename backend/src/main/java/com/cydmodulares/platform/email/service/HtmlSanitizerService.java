package com.cydmodulares.platform.email.service;

import com.cydmodulares.platform.shared.error.BadRequestException;
import org.owasp.html.PolicyFactory;
import org.owasp.html.Sanitizers;
import org.springframework.stereotype.Service;

import java.util.regex.Pattern;

@Service
public class HtmlSanitizerService {

    private static final Pattern ETIQUETA_HTML = Pattern.compile("<[a-zA-Z!/][^>]*>");
    private static final PolicyFactory POLITICA = Sanitizers.FORMATTING
            .and(Sanitizers.BLOCKS)
            .and(Sanitizers.LINKS);

    public String sanitizar(String mensaje) {
        if (mensaje == null || mensaje.isBlank()) {
            throw new BadRequestException("El mensaje es obligatorio");
        }

        String resultado = ETIQUETA_HTML.matcher(mensaje).find()
                ? POLITICA.sanitize(mensaje)
                : mensaje;

        if (resultado.isBlank()) {
            throw new BadRequestException("El mensaje no contiene contenido permitido");
        }
        return resultado;
    }
}
