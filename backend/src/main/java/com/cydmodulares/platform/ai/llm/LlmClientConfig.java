package com.cydmodulares.platform.ai.llm;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Locale;

@Configuration
public class LlmClientConfig {

    @Bean
    public LlmClient llmClient(
            @Value("${app.ai.provider:local}") String proveedor,
            @Value("${app.ai.api-key:}") String apiKey,
            @Value("${app.ai.model:}") String modelo,
            @Value("${app.ai.base-url:}") String baseUrl
    ) {
        String provider = proveedor == null ? "local" : proveedor.trim().toLowerCase(Locale.ROOT);
        return switch (provider) {
            case "openai" -> new OpenAiLlmClient(
                    apiKey,
                    modelo.isBlank() ? "gpt-4o-mini" : modelo,
                    baseUrl.isBlank() ? "https://api.openai.com/v1" : baseUrl
            );
            case "anthropic" -> new AnthropicLlmClient(
                    apiKey,
                    modelo.isBlank() ? "claude-3-5-sonnet-latest" : modelo,
                    baseUrl.isBlank() ? "https://api.anthropic.com" : baseUrl
            );
            case "gemini" -> new GeminiLlmClient(
                    apiKey,
                    modelo.isBlank() ? "gemini-2.5-flash" : modelo,
                    baseUrl.isBlank() ? "https://generativelanguage.googleapis.com" : baseUrl
            );
            default -> new LocalLlmClient();
        };
    }
}
