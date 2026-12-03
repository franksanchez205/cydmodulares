package com.cydmodulares.platform.ai.llm;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

public class OpenAiLlmClient implements LlmClient {

    private final String apiKey;
    private final String model;
    private final String baseUrl;
    private final RestClient restClient;

    public OpenAiLlmClient(String apiKey, String model, String baseUrl) {
        this(apiKey, model, RestClient.builder().baseUrl(baseUrl).build());
    }

    OpenAiLlmClient(String apiKey, String model, RestClient restClient) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = model;
        this.baseUrl = "";
        this.restClient = restClient;
    }

    @Override
    public String completar(String systemPrompt, String userPrompt) {
        JsonNode respuesta = restClient.post()
                .uri("/chat/completions")
                .header("Authorization", "Bearer " + apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "model", model,
                        "temperature", 0.2,
                        "messages", List.of(
                                Map.of("role", "system", "content", systemPrompt),
                                Map.of("role", "user", "content", userPrompt)
                        )
                ))
                .retrieve()
                .body(JsonNode.class);

        if (respuesta == null) {
            throw new IllegalStateException("OpenAI devolvió una respuesta vacía");
        }
        JsonNode contenido = respuesta.path("choices").path(0).path("message").path("content");
        if (contenido.isMissingNode() || contenido.asText().isBlank()) {
            throw new IllegalStateException("OpenAI no devolvió contenido");
        }
        return contenido.asText().trim();
    }

    @Override
    public String proveedor() {
        return "openai";
    }

    @Override
    public boolean configurado() {
        return !apiKey.isBlank();
    }
}
