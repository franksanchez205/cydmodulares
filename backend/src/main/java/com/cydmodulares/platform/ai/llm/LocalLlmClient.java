package com.cydmodulares.platform.ai.llm;

public class LocalLlmClient implements LlmClient {

    @Override
    public String completar(String systemPrompt, String userPrompt) {
        throw new IllegalStateException("No hay proveedor LLM configurado");
    }

    @Override
    public String proveedor() {
        return "local-rag";
    }

    @Override
    public boolean configurado() {
        return false;
    }
}
