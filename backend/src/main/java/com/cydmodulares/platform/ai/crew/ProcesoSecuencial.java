package com.cydmodulares.platform.ai.crew;

import com.cydmodulares.platform.ai.llm.LlmClient;
import com.cydmodulares.platform.shared.error.BadRequestException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Ejecuta las tareas en orden estricto. Cada tarea recibe las salidas de
 * las tareas declaradas en su contexto, nunca las futuras. Equivalente a
 * Crew(process=Process.sequential).
 */
public class ProcesoSecuencial {

    private final LlmClient llmClient;

    public ProcesoSecuencial(LlmClient llmClient) {
        this.llmClient = llmClient;
    }

    public Map<String, String> ejecutar(List<Tarea> tareas, Map<String, String> entradas) {
        Map<String, String> salidas = new LinkedHashMap<>();
        for (Tarea tarea : tareas) {
            String prompt = prompt(tarea, entradas, salidas);
            String salida = llmClient.completar(tarea.agente().systemPrompt(), prompt);
            if (salida == null || salida.isBlank()) {
                throw new BadRequestException("El agente '" + tarea.agente().rol()
                        + "' no produjo salida para la tarea '" + tarea.nombre() + "'.");
            }
            salidas.put(tarea.nombre(), salida.trim());
        }
        return salidas;
    }

    private String prompt(Tarea tarea, Map<String, String> entradas, Map<String, String> salidas) {
        StringBuilder prompt = new StringBuilder(renderizar(tarea.nombre(), tarea.descripcion(), entradas));

        if (!tarea.contexto().isEmpty()) {
            prompt.append("\n\nContexto de tareas previas:\n");
            for (String dependencia : tarea.contexto()) {
                String salida = salidas.get(dependencia);
                if (salida == null) {
                    throw new IllegalStateException("La tarea '" + tarea.nombre()
                            + "' depende de '" + dependencia + "', que no se ejecutó antes.");
                }
                prompt.append("### ").append(dependencia).append('\n').append(salida).append("\n\n");
            }
        }

        return prompt.append("\nSalida esperada:\n").append(tarea.salidaEsperada()).toString();
    }

    private String renderizar(String nombreTarea, String plantilla, Map<String, String> entradas) {
        String resultado = plantilla;
        for (Map.Entry<String, String> entrada : entradas.entrySet()) {
            resultado = resultado.replace("{{" + entrada.getKey() + "}}", entrada.getValue());
        }
        if (resultado.contains("{{")) {
            throw new IllegalStateException("La tarea '" + nombreTarea + "' tiene placeholders sin resolver.");
        }
        return resultado;
    }
}
