package com.cydmodulares.platform.ai.service;

import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;

@Component
public class DomainGuard {

    private static final List<String> TEMAS_PROHIBIDOS = List.of(
            "tramite migratorio",
            "tramites migratorios",
            "visa",
            "visado",
            "pasaporte",
            "extranjeria",
            "permiso de trabajo",
            "residencia permanente",
            "ciudadania",
            "asilo",
            "deportacion",
            "frontera"
    );

    public boolean bloqueado(String mensaje) {
        String normalizado = normalizar(mensaje);
        return TEMAS_PROHIBIDOS.stream().anyMatch(normalizado::contains);
    }

    public String respuestaDeLimite() {
        return "Solo puedo ayudar con la operación y la documentación de CYD Modulares: "
                + "POS, inventario, ventas, factura, panel de correos, permisos y arquitectura. "
                + "No respondo sobre trámites migratorios ni temas ajenos al proyecto.";
    }

    private String normalizar(String mensaje) {
        return Normalizer.normalize(mensaje == null ? "" : mensaje, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);
    }
}
