package com.cydmodulares.platform.ai.web;

import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Detecta y prepara consultas web solicitadas explícitamente por el usuario.
 * La búsqueda nunca se ejecuta por iniciativa del agente.
 */
@Component
public class WebSearchIntent {

    private static final Pattern SOLICITUD = Pattern.compile(
            "\\b(busca|buscar|buscame|consulta|consultar|averigua|averiguar|investiga|investigar)\\b"
                    + "[\\s\\S]*\\b(web|internet|online|en linea)\\b"
                    + "|\\b(en la web|en internet|consulta web)\\b");
    private static final Pattern CORREO = Pattern.compile("[\\w.+-]+@[\\w-]+\\.[\\w.]+");
    private static final Pattern CELULAR = Pattern.compile(
            "\\b(?:\\+?57[\\s.-]?)?3\\d{2}[\\s.-]?\\d{3}[\\s.-]?\\d{4}\\b");

    public boolean solicitada(String mensaje) {
        return SOLICITUD.matcher(normalizar(mensaje)).find();
    }

    public boolean contieneDatosPersonales(String mensaje) {
        String texto = mensaje == null ? "" : mensaje;
        return CORREO.matcher(texto).find() || CELULAR.matcher(texto).find();
    }

    public String consulta(String mensaje) {
        String original = mensaje == null ? "" : mensaje.trim();
        String limpia = original
                .replaceAll("(?i)\\b(busca|buscar|búscame|consulta|consultar|"
                        + "averigua|averiguar|investiga|investigar)\\b", " ")
                .replaceAll("(?i)\\b(en\\s+la\\s+web|en\\s+internet|en\\s+línea|online|web|internet)\\b", " ")
                .replaceAll("(?i)\\b(sobre|acerca\\s+de|por\\s+favor)\\b", " ")
                .replaceAll("\\s+", " ")
                .trim();
        return recortar(limpia.length() >= 3 ? limpia : original, 200);
    }

    private String normalizar(String mensaje) {
        return Normalizer.normalize(mensaje == null ? "" : mensaje, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);
    }

    private String recortar(String texto, int maximo) {
        return texto.length() <= maximo ? texto : texto.substring(0, maximo);
    }
}
