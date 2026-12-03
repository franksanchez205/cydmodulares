package com.cydmodulares.platform.shared.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;

class RateLimitInterceptorTest {

    private final RateLimitInterceptor interceptor =
            new RateLimitInterceptor(2, 60, new ObjectMapper().findAndRegisterModules());

    @Test
    void permiteHastaElLimiteYLuegoResponde429() throws Exception {
        MockHttpServletRequest primera = peticion();
        MockHttpServletResponse respuesta = new MockHttpServletResponse();

        assertThat(interceptor.preHandle(primera, respuesta, new Object())).isTrue();
        assertThat(interceptor.preHandle(peticion(), respuesta, new Object())).isTrue();

        MockHttpServletResponse bloqueada = new MockHttpServletResponse();
        assertThat(interceptor.preHandle(peticion(), bloqueada, new Object())).isFalse();
        assertThat(bloqueada.getStatus()).isEqualTo(429);
        assertThat(bloqueada.getContentAsString()).contains("Demasiadas solicitudes");
    }

    @Test
    void lasPeticionesDeLecturaNoConsumenLimite() throws Exception {
        RateLimitInterceptor limitado = new RateLimitInterceptor(1, 60, new ObjectMapper().findAndRegisterModules());
        MockHttpServletRequest get = peticion();
        get.setMethod("GET");

        assertThat(limitado.preHandle(get, new MockHttpServletResponse(), new Object())).isTrue();
        assertThat(limitado.preHandle(get, new MockHttpServletResponse(), new Object())).isTrue();
        assertThat(limitado.preHandle(peticion(), new MockHttpServletResponse(), new Object())).isTrue();
    }

    private MockHttpServletRequest peticion() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/agente/chat");
        request.setRemoteAddr("127.0.0.1");
        return request;
    }
}
