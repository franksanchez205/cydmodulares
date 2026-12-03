package com.cydmodulares.platform.ai.llm;

public interface LlmClient {

    String completar(String systemPrompt, String userPrompt);

    String proveedor();

    boolean configurado();
}
