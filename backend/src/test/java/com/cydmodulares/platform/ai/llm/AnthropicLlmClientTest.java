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

class AnthropicLlmClientTest {

    @Test
    void completaYExponeProveedorConfigurado() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://llm.test");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        AnthropicLlmClient client = new AnthropicLlmClient("test-key", "claude-test", builder.build());

        server.expect(requestTo("http://llm.test/v1/messages"))
                .andExpect(method(POST))
                .andExpect(header("x-api-key", "test-key"))
                .andExpect(header("anthropic-version", "2023-06-01"))
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andRespond(withSuccess("{\"content\":[{\"text\":\"  hola  \"}]}", MediaType.APPLICATION_JSON));

        assertThat(client.configurado()).isTrue();
        assertThat(client.proveedor()).isEqualTo("anthropic");
        assertThat(client.completar("sistema", "usuario")).isEqualTo("hola");
        server.verify();
    }

    @Test
    void fallaConRespuestaVaciaOInvalida() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://llm.test");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        AnthropicLlmClient client = new AnthropicLlmClient("k", "m", builder.build());

        server.expect(requestTo("http://llm.test/v1/messages"))
                .andRespond(withSuccess("{\"content\":[{\"text\":\"\"}]}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.completar("s", "u"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("contenido");
        server.verify();
    }

    @Test
    void sinApiKeyNoEstaConfigurado() {
        AnthropicLlmClient client = new AnthropicLlmClient(null, "m", "http://llm.test");
        assertThat(client.configurado()).isFalse();
        assertThat(client.proveedor()).isEqualTo("anthropic");
    }
}
