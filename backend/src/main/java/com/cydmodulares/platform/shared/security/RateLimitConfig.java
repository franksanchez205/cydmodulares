package com.cydmodulares.platform.shared.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class RateLimitConfig implements WebMvcConfigurer {

    private final RateLimitInterceptor interceptor;
    private final RateLimitInterceptor resetInterceptor;

    public RateLimitConfig(
            @Value("${app.rate-limit.max-solicitudes:20}") int maxSolicitudes,
            @Value("${app.rate-limit.ventana-segundos:60}") long ventanaSegundos,
            @Value("${app.reset.rate-max-por-ip:10}") int resetMaxPorIp,
            @Value("${app.reset.rate-ventana-minutos:15}") long resetVentanaMinutos,
            ObjectMapper objectMapper
    ) {
        this.interceptor = new RateLimitInterceptor(maxSolicitudes, ventanaSegundos, objectMapper);
        this.resetInterceptor = new RateLimitInterceptor(
                resetMaxPorIp, resetVentanaMinutos * 60, objectMapper);
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(interceptor)
                .addPathPatterns(
                        "/api/emails",
                        "/api/ventas/*/factura/email",
                        "/api/agente/chat",
                        "/api/agente/resumen-ejecutivo");
        registry.addInterceptor(resetInterceptor)
                .addPathPatterns(
                        "/api/auth/password-reset/request",
                        "/api/auth/password-reset/confirm");
    }
}
