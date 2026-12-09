package com.cydmodulares.platform.ai.dto;

public record ResumenEjecutivoResponse(
        String periodo,
        String resumen,
        String consolidado,
        String analisis,
        String proveedor
) {
}
