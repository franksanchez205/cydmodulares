package com.cydmodulares.platform.ai.llm;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GeminiLlmClientTest {

    @Test
    void completaYExtraeRespuesta() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://generativelanguage.googleapis.com");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GeminiLlmClient client = new GeminiLlmClient("test-key", "gemini-2.5-flash", builder.build());

        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=test-key"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("""
                        {"candidates":[{"content":{"parts":[{"text":"Respuesta Gemini"}]}}]}
                        """, MediaType.APPLICATION_JSON));

        String respuesta = client.completar("sistema", "usuario");

        assertThat(respuesta).isEqualTo("Respuesta Gemini");
        assertThat(client.proveedor()).isEqualTo("gemini");
        assertThat(client.configurado()).isTrue();
        server.verify();
    }

    @Test
    void sinApiKeyNoEstaConfigurado() {
        GeminiLlmClient client = new GeminiLlmClient("", "gemini-2.5-flash", "https://generativelanguage.googleapis.com");
        assertThat(client.configurado()).isFalse();
    }
}
