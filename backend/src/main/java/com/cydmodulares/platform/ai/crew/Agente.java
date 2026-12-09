package com.cydmodulares.platform.ai.crew;

/**
 * Especialista del pipeline: rol, objetivo y trasfondo, más las reglas
 * de negocio que se inyectan en cada llamada al proveedor LLM.
 */
public record Agente(String rol, String objetivo, String trasfondo, String reglas) {

    public String systemPrompt() {
        return """
                Rol: %s
                Objetivo: %s
                Enfoque: %s

                %s
                """.formatted(rol, objetivo, trasfondo, reglas);
    }
}
