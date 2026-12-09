package com.cydmodulares.platform.ai.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Búsqueda web sin credenciales sobre la API pública de Wikipedia en español.
 * Solo se envía el tema consultado; nunca datos del usuario ni de clientes.
 */
public class WikipediaWebSearchClient implements WebSearchClient {

    private static final Logger log = LoggerFactory.getLogger(WikipediaWebSearchClient.class);

    private final String baseUrl;
    private final int timeoutSeconds;
    private final int maxResultados;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public WikipediaWebSearchClient(
            String baseUrl,
            int timeoutSeconds,
            int maxResultados,
            ObjectMapper objectMapper
    ) {
        String base = baseUrl == null || baseUrl.isBlank()
                ? "https://es.wikipedia.org"
                : baseUrl.trim();
        this.baseUrl = base.endsWith("/") ? base.substring(0, base.length() - 1) : base;
        this.timeoutSeconds = Math.max(2, timeoutSeconds);
        this.maxResultados = Math.max(1, Math.min(8, maxResultados));
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(this.timeoutSeconds))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    @Override
    public List<WebResult> buscar(String consulta, int maximo) {
        if (consulta == null || consulta.isBlank()) {
            return List.of();
        }
        int limite = Math.max(1, Math.min(maximo <= 0 ? maxResultados : maximo, maxResultados));
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(urlBusqueda(consulta, limite)))
                    .timeout(Duration.ofSeconds(timeoutSeconds))
                    .header("User-Agent", "CYDModulares/1.0 (asistente interno)")
                    .header("Accept", "application/json")
                    .GET()
                    .build();
            HttpResponse<String> response = httpClient.send(
                    request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() != 200) {
                log.warn("Búsqueda web Wikipedia devolvió HTTP {}", response.statusCode());
                return List.of();
            }
            return interpretar(response.body(), limite);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            log.warn("Búsqueda web Wikipedia interrumpida");
            return List.of();
        } catch (Exception ex) {
            log.warn("Búsqueda web Wikipedia falló: {}", ex.getMessage());
            return List.of();
        }
    }

    String urlBusqueda(String consulta, int limite) {
        return baseUrl + "/w/api.php?action=query&generator=search&gsrsearch="
                + URLEncoder.encode(consulta, StandardCharsets.UTF_8)
                + "&gsrlimit=" + limite
                + "&prop=extracts%7Cinfo&exintro=1&explaintext=1&inprop=url"
                + "&format=json&formatversion=2";
    }

    List<WebResult> interpretar(String json, int maximo) {
        try {
            JsonNode raiz = objectMapper.readTree(json);
            JsonNode pagesNode = raiz.path("query").path("pages");
            if (!pagesNode.isArray()) {
                return List.of();
            }
            List<JsonNode> pages = new ArrayList<>();
            pagesNode.forEach(pages::add);
            pages.sort(Comparator.comparingInt(page -> page.path("index").asInt()));

            int limite = Math.max(1, maximo);
            List<WebResult> resultados = new ArrayList<>();
            for (JsonNode page : pages) {
                String titulo = page.path("title").asText("").trim();
                String url = page.path("fullurl").asText("").trim();
                String extracto = normalizarTexto(page.path("extract").asText(""));
                if (!titulo.isBlank() && !url.isBlank()) {
                    resultados.add(new WebResult(titulo, url, recortar(extracto, 500)));
                }
                if (resultados.size() >= limite) {
                    break;
                }
            }
            return resultados;
        } catch (Exception ex) {
            log.warn("No se pudo interpretar la respuesta web: {}", ex.getMessage());
            return List.of();
        }
    }

    @Override
    public String proveedor() {
        return "wikipedia";
    }

    @Override
    public boolean configurado() {
        return true;
    }

    private String normalizarTexto(String texto) {
        return texto == null ? "" : texto.trim().replaceAll("\\s+", " ");
    }

    private String recortar(String texto, int maximo) {
        return texto.length() <= maximo ? texto : texto.substring(0, maximo) + "…";
    }
}
