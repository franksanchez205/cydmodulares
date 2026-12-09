package com.cydmodulares.platform.ai.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TavilyWebSearchClientTest {

    @Test
    void sinClaveQuedaDeshabilitada() {
        TavilyWebSearchClient client = new TavilyWebSearchClient(
                " ", "https://api.tavily.com", 5, 4, new ObjectMapper());

        assertThat(client.configurado()).isFalse();
        assertThat(client.buscar("muebles", 4)).isEmpty();
    }

    @Test
    void interpretaResultadosDeTavily() {
        TavilyWebSearchClient client = new TavilyWebSearchClient(
                "clave", "https://api.tavily.com", 5, 4, new ObjectMapper());
        String json = """
                {"results":[
                  {"title":"Muebles modulares","url":"https://ejemplo.com/muebles",
                   "content":"Contenido   sobre muebles","score":0.9},
                  {"title":"Diseño","url":"https://ejemplo.com/diseno","content":"Diseño","score":0.8}
                ]}
                """;

        List<WebResult> resultados = client.interpretar(json, 1);

        assertThat(resultados).hasSize(1);
        assertThat(resultados.get(0).titulo()).isEqualTo("Muebles modulares");
        assertThat(resultados.get(0).fragmento()).isEqualTo("Contenido sobre muebles");
    }

    @Test
    void devuelveVacioConRespuestaInvalida() {
        TavilyWebSearchClient client = new TavilyWebSearchClient(
                "clave", "https://api.tavily.com", 5, 4, new ObjectMapper());

        assertThat(client.interpretar("{}", 3)).isEmpty();
        assertThat(client.interpretar("no-es-json", 3)).isEmpty();
    }
}
