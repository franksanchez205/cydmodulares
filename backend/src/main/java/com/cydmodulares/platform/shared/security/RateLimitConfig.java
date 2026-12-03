package com.cydmodulares.platform.shared.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class RateLimitConfig implements WebMvcConfigurer {

    private final RateLimitInterceptor interceptor;

    public RateLimitConfig(
            @Value("${app.rate-limit.max-solicitudes:20}") int maxSolicitudes,
            @Value("${app.rate-limit.ventana-segundos:60}") long ventanaSegundos,
            ObjectMapper objectMapper
    ) {
        this.interceptor = new RateLimitInterceptor(maxSolicitudes, ventanaSegundos, objectMapper);
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(interceptor)
                .addPathPatterns("/api/emails", "/api/ventas/*/factura/email", "/api/agente/chat");
    }
}
