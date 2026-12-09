package com.cydmodulares.platform.ai.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Búsqueda web general sobre Tavily. Requiere WEB_SEARCH_API_KEY;
 * sin clave queda deshabilitada y el agente lo informa.
 */
public class TavilyWebSearchClient implements WebSearchClient {

    private static final Logger log = LoggerFactory.getLogger(TavilyWebSearchClient.class);

    private final String apiKey;
    private final String baseUrl;
    private final int timeoutSeconds;
    private final int maxResultados;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public TavilyWebSearchClient(
            String apiKey,
            String baseUrl,
            int timeoutSeconds,
            int maxResultados,
            ObjectMapper objectMapper
    ) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        String base = baseUrl == null || baseUrl.isBlank()
                ? "https://api.tavily.com"
                : baseUrl.trim();
        this.baseUrl = base.endsWith("/") ? base.substring(0, base.length() - 1) : base;
        this.timeoutSeconds = Math.max(2, timeoutSeconds);
        this.maxResultados = Math.max(1, Math.min(8, maxResultados));
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(this.timeoutSeconds))
                .build();
    }

    @Override
    public List<WebResult> buscar(String consulta, int maximo) {
        if (!configurado() || consulta == null || consulta.isBlank()) {
            return List.of();
        }
        int limite = Math.max(1, Math.min(maximo <= 0 ? maxResultados : maximo, maxResultados));
        try {
            ObjectNode cuerpo = objectMapper.createObjectNode();
            cuerpo.put("api_key", apiKey);
            cuerpo.put("query", consulta);
            cuerpo.put("search_depth", "basic");
            cuerpo.put("max_results", limite);
            cuerpo.put("include_answer", false);

            HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/search"))
                    .timeout(Duration.ofSeconds(timeoutSeconds))
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .header("User-Agent", "CYDModulares/1.0 (asistente interno)")
                    .POST(HttpRequest.BodyPublishers.ofString(
                            objectMapper.writeValueAsString(cuerpo), StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> response = httpClient.send(
                    request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() != 200) {
                log.warn("Búsqueda web Tavily devolvió HTTP {}", response.statusCode());
                return List.of();
            }
            return interpretar(response.body(), limite);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            log.warn("Búsqueda web Tavily interrumpida");
            return List.of();
        } catch (Exception ex) {
            log.warn("Búsqueda web Tavily falló: {}", ex.getMessage());
            return List.of();
        }
    }

    List<WebResult> interpretar(String json, int maximo) {
        try {
            JsonNode resultados = objectMapper.readTree(json).path("results");
            if (!resultados.isArray()) {
                return List.of();
            }
            int limite = Math.max(1, maximo);
            List<WebResult> lista = new ArrayList<>();
            for (JsonNode resultado : resultados) {
                String titulo = resultado.path("title").asText("").trim();
                String url = resultado.path("url").asText("").trim();
                String contenido = normalizarTexto(resultado.path("content").asText(""));
                if (!titulo.isBlank() && !url.isBlank()) {
                    lista.add(new WebResult(titulo, url, recortar(contenido, 500)));
                }
                if (lista.size() >= limite) {
                    break;
                }
            }
            return lista;
        } catch (Exception ex) {
            log.warn("No se pudo interpretar la respuesta web: {}", ex.getMessage());
            return List.of();
        }
    }

    @Override
    public String proveedor() {
        return "tavily";
    }

    @Override
    public boolean configurado() {
        return !apiKey.isBlank();
    }

    private String normalizarTexto(String texto) {
        return texto == null ? "" : texto.trim().replaceAll("\\s+", " ");
    }

    private String recortar(String texto, int maximo) {
        return texto.length() <= maximo ? texto : texto.substring(0, maximo) + "…";
    }
}
