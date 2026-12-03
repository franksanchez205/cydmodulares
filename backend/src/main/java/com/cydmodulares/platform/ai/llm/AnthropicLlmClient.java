package com.cydmodulares.platform.ai.llm;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

public class AnthropicLlmClient implements LlmClient {

    private final String apiKey;
    private final String model;
    private final String baseUrl;
    private final RestClient restClient;

    public AnthropicLlmClient(String apiKey, String model, String baseUrl) {
        this(apiKey, model, RestClient.builder().baseUrl(baseUrl).build());
    }

    AnthropicLlmClient(String apiKey, String model, RestClient restClient) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = model;
        this.baseUrl = "";
        this.restClient = restClient;
    }

    @Override
    public String completar(String systemPrompt, String userPrompt) {
        JsonNode respuesta = restClient.post()
                .uri("/v1/messages")
                .header("x-api-key", apiKey)
                .header("anthropic-version", "2023-06-01")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "model", model,
                        "max_tokens", 900,
                        "temperature", 0.2,
                        "system", systemPrompt,
                        "messages", List.of(Map.of("role", "user", "content", userPrompt))
                ))
                .retrieve()
                .body(JsonNode.class);

        if (respuesta == null) {
            throw new IllegalStateException("Anthropic devolvió una respuesta vacía");
        }
        JsonNode contenido = respuesta.path("content").path(0).path("text");
        if (contenido.isMissingNode() || contenido.asText().isBlank()) {
            throw new IllegalStateException("Anthropic no devolvió contenido");
        }
        return contenido.asText().trim();
    }

    @Override
    public String proveedor() {
        return "anthropic";
    }

    @Override
    public boolean configurado() {
        return !apiKey.isBlank();
    }
}
