package com.cydmodulares.platform.ai.llm;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

public class GeminiLlmClient implements LlmClient {

    private final String apiKey;
    private final String model;
    private final RestClient restClient;

    public GeminiLlmClient(String apiKey, String model, String baseUrl) {
        this(apiKey, model, RestClient.builder().baseUrl(baseUrl).build());
    }

    GeminiLlmClient(String apiKey, String model, RestClient restClient) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = model == null ? "" : model.trim();
        this.restClient = restClient;
    }

    @Override
    public String completar(String systemPrompt, String userPrompt) {
        String path = "/v1beta/models/" + model + ":generateContent?key=" + apiKey;
        JsonNode respuesta = restClient.post()
                .uri(path)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "systemInstruction", Map.of("parts", List.of(Map.of("text", systemPrompt))),
                        "contents", List.of(Map.of(
                                "role", "user",
                                "parts", List.of(Map.of("text", userPrompt))
                        )),
                        "generationConfig", Map.of("temperature", 0.2)
                ))
                .retrieve()
                .body(JsonNode.class);

        if (respuesta == null) {
            throw new IllegalStateException("Gemini devolvió una respuesta vacía");
        }
        JsonNode contenido = respuesta.path("candidates").path(0).path("content").path("parts").path(0).path("text");
        if (contenido.isMissingNode() || contenido.asText().isBlank()) {
            throw new IllegalStateException("Gemini no devolvió contenido");
        }
        return contenido.asText().trim();
    }

    @Override
    public String proveedor() {
        return "gemini";
    }

    @Override
    public boolean configurado() {
        return !apiKey.isBlank() && !model.isBlank();
    }
}
