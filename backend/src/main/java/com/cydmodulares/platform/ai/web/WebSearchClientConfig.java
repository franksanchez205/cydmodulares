package com.cydmodulares.platform.ai.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;
import java.util.Locale;

@Configuration
public class WebSearchClientConfig {

    @Bean
    public WebSearchClient webSearchClient(
            @Value("${app.web-search.enabled:true}") boolean habilitada,
            @Value("${app.web-search.provider:wikipedia}") String proveedor,
            @Value("${app.web-search.api-key:}") String apiKey,
            @Value("${app.web-search.base-url:}") String baseUrl,
            @Value("${app.web-search.max-resultados:4}") int maxResultados,
            @Value("${app.web-search.timeout-seconds:6}") int timeoutSeconds,
            ObjectMapper objectMapper
    ) {
        if (!habilitada) {
            return new DeshabilitadaWebSearchClient();
        }
        String nombre = proveedor == null
                ? "wikipedia"
                : proveedor.trim().toLowerCase(Locale.ROOT);
        if ("tavily".equals(nombre)) {
            return new TavilyWebSearchClient(apiKey, baseUrl, timeoutSeconds, maxResultados, objectMapper);
        }
        return new WikipediaWebSearchClient(baseUrl, timeoutSeconds, maxResultados, objectMapper);
    }

    private static final class DeshabilitadaWebSearchClient implements WebSearchClient {

        @Override
        public List<WebResult> buscar(String consulta, int maximo) {
            return List.of();
        }

        @Override
        public String proveedor() {
            return "deshabilitada";
        }

        @Override
        public boolean configurado() {
            return false;
        }
    }
}
