package com.cydmodulares.platform.ai.llm;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;

class LlmClientConfigTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(LlmClientConfig.class, Props.class);

    @Test
    void porDefectoUsaLocal() {
        runner.run(ctx -> {
            LlmClient client = ctx.getBean(LlmClient.class);
            assertThat(client).isInstanceOf(LocalLlmClient.class);
            assertThat(client.configurado()).isFalse();
        });
    }

    @Test
    void seleccionaOpenAi() {
        runner.withPropertyValues("app.ai.provider=openai", "app.ai.api-key=k", "app.ai.model=m", "app.ai.base-url=http://x")
                .run(ctx -> {
                    LlmClient client = ctx.getBean(LlmClient.class);
                    assertThat(client).isInstanceOf(OpenAiLlmClient.class);
                    assertThat(client.proveedor()).isEqualTo("openai");
                    assertThat(client.configurado()).isTrue();
                });
    }

    @Test
    void seleccionaAnthropic() {
        runner.withPropertyValues("app.ai.provider=anthropic", "app.ai.api-key=k")
                .run(ctx -> {
                    LlmClient client = ctx.getBean(LlmClient.class);
                    assertThat(client).isInstanceOf(AnthropicLlmClient.class);
                    assertThat(client.proveedor()).isEqualTo("anthropic");
                });
    }

    @Test
    void seleccionaGemini() {
        runner.withPropertyValues("app.ai.provider=gemini", "app.ai.api-key=k", "app.ai.model=gemini-2.5-flash")
                .run(ctx -> {
                    LlmClient client = ctx.getBean(LlmClient.class);
                    assertThat(client).isInstanceOf(GeminiLlmClient.class);
                    assertThat(client.proveedor()).isEqualTo("gemini");
                    assertThat(client.configurado()).isTrue();
                });
    }

    @Configuration
    static class Props {
        @Bean
        String placeholder() { return "x"; }
    }
}
