package com.cydmodulares.platform.ai.crew;

import com.cydmodulares.platform.ai.llm.LlmClient;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProcesoSecuencialTest {

    private static final Agente AGENTE = new Agente("Analista", "Objetivo", "Enfoque", "Reglas");

    @Test
    void ejecutaEnOrdenYPropagaContexto() {
        CapturaLlm llm = new CapturaLlm();
        ProcesoSecuencial proceso = new ProcesoSecuencial(llm);

        Map<String, String> salidas = proceso.ejecutar(
                List.of(
                        new Tarea("datos", AGENTE, "Periodo {{periodo}}", "KPIs", List.of()),
                        new Tarea("analisis", AGENTE, "Analiza", "Análisis", List.of("datos")),
                        new Tarea("resumen", AGENTE, "Redacta", "Resumen", List.of("datos", "analisis"))),
                Map.of("periodo", "noviembre"));

        assertThat(salidas.keySet()).containsExactly("datos", "analisis", "resumen");
        assertThat(llm.prompts).hasSize(3);
        assertThat(llm.prompts.get(0)).contains("Periodo noviembre").doesNotContain("Contexto de tareas previas");
        assertThat(llm.prompts.get(1)).contains("### datos", "salida-datos");
        assertThat(llm.prompts.get(2)).contains("### datos", "### analisis", "salida-datos", "salida-analisis");
    }

    @Test
    void fallaSiLaDependenciaNoSeEjecutoAntes() {
        ProcesoSecuencial proceso = new ProcesoSecuencial(new CapturaLlm());

        assertThatThrownBy(() -> proceso.ejecutar(
                List.of(new Tarea("resumen", AGENTE, "Redacta", "Resumen", List.of("datos"))),
                Map.of()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("datos");
    }

    @Test
    void fallaSiQuedanPlaceholdersSinResolver() {
        ProcesoSecuencial proceso = new ProcesoSecuencial(new CapturaLlm());

        assertThatThrownBy(() -> proceso.ejecutar(
                List.of(new Tarea("datos", AGENTE, "Periodo {{periodo}}", "KPIs", List.of())),
                Map.of()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("placeholders");
    }

    private static final class CapturaLlm implements LlmClient {

        private final List<String> prompts = new ArrayList<>();
        private int llamadas;

        @Override
        public String completar(String systemPrompt, String userPrompt) {
            prompts.add(userPrompt);
            llamadas++;
            return switch (llamadas) {
                case 1 -> "salida-datos";
                case 2 -> "salida-analisis";
                default -> "salida-resumen";
            };
        }

        @Override
        public String proveedor() {
            return "captura";
        }

        @Override
        public boolean configurado() {
            return true;
        }
    }
}
