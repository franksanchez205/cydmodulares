package com.cydmodulares.platform.ai.llm;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.http.HttpMethod.POST;

class OpenAiLlmClientTest {

    @Test
    void completaYExponeProveedorConfigurado() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://llm.test/v1");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        OpenAiLlmClient client = new OpenAiLlmClient("test-key", "gpt-test", builder.build());

        server.expect(requestTo("http://llm.test/v1/chat/completions"))
                .andExpect(method(POST))
                .andExpect(header("Authorization", "Bearer test-key"))
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andRespond(withSuccess("{\"choices\":[{\"message\":{\"content\":\"  hola  \"}}]}", MediaType.APPLICATION_JSON));

        assertThat(client.configurado()).isTrue();
        assertThat(client.proveedor()).isEqualTo("openai");
        assertThat(client.completar("sistema", "usuario")).isEqualTo("hola");
        server.verify();
    }

    @Test
    void fallaConRespuestaVaciaOInvalida() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://llm.test/v1");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        OpenAiLlmClient client = new OpenAiLlmClient("k", "m", builder.build());

        server.expect(requestTo("http://llm.test/v1/chat/completions"))
                .andRespond(withSuccess("{\"choices\":[{\"message\":{\"content\":\"\"}}]}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.completar("s", "u"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("contenido");
        server.verify();
    }

    @Test
    void sinApiKeyNoEstaConfigurado() {
        OpenAiLlmClient client = new OpenAiLlmClient(" ", "m", "http://llm.test/v1");
        assertThat(client.configurado()).isFalse();
        assertThat(client.proveedor()).isEqualTo("openai");
    }
}
