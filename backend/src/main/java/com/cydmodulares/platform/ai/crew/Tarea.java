package com.cydmodulares.platform.ai.crew;

import java.util.List;

/**
 * Unidad de trabajo de un agente. El nombre identifica la salida y el
 * contexto declara de qué tareas previas depende (equivalente a
 * Task(agent=..., context=[...]) de CrewAI).
 */
public record Tarea(
        String nombre,
        Agente agente,
        String descripcion,
        String salidaEsperada,
        List<String> contexto
) {

    public Tarea {
        contexto = contexto == null ? List.of() : List.copyOf(contexto);
    }
}
