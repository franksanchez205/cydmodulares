package com.cydmodulares.platform.ai.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class WikipediaWebSearchClientTest {

    private final WikipediaWebSearchClient client =
            new WikipediaWebSearchClient("https://es.wikipedia.org", 5, 4, new ObjectMapper());

    @Test
    void interpretaPaginasOrdenadasPorIndice() {
        String json = """
                {"query":{"pages":[
                  {"title":"Segundo","fullurl":"https://es.wikipedia.org/wiki/Segundo","extract":"Otro","index":2},
                  {"title":"Mueble modular","fullurl":"https://es.wikipedia.org/wiki/Mueble_modular",
                   "extract":"Texto   con  espacios","index":1}
                ]}}
                """;

        List<WebResult> resultados = client.interpretar(json, 2);

        assertThat(resultados).hasSize(2);
        assertThat(resultados.get(0).titulo()).isEqualTo("Mueble modular");
        assertThat(resultados.get(0).url()).contains("Mueble_modular");
        assertThat(resultados.get(0).fragmento()).isEqualTo("Texto con espacios");
        assertThat(resultados.get(1).titulo()).isEqualTo("Segundo");
    }

    @Test
    void respetaElMaximoDeResultados() {
        String json = """
                {"query":{"pages":[
                  {"title":"Uno","fullurl":"https://es.wikipedia.org/wiki/Uno","extract":"a","index":1},
                  {"title":"Dos","fullurl":"https://es.wikipedia.org/wiki/Dos","extract":"b","index":2},
                  {"title":"Tres","fullurl":"https://es.wikipedia.org/wiki/Tres","extract":"c","index":3}
                ]}}
                """;

        assertThat(client.interpretar(json, 2)).hasSize(2);
    }

    @Test
    void construyeUrlValidaConPipeCodificado() {
        String url = client.urlBusqueda("tendencias de muebles modulares 2026", 4);

        assertThat(URI.create(url).getRawQuery())
                .contains("gsrsearch=tendencias+de+muebles+modulares+2026")
                .contains("prop=extracts%7Cinfo");
    }

    @Test
    void devuelveVacioConRespuestaInvalida() {
        assertThat(client.interpretar("no-es-json", 3)).isEmpty();
        assertThat(client.interpretar("{}", 3)).isEmpty();
    }
}
