package com.cydmodulares.platform.shared.security;

import com.cydmodulares.platform.shared.error.ApiError;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.servlet.HandlerInterceptor;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Límite básico de solicitudes por usuario para las acciones sensibles:
 * envío de correo y consultas al agente. Ventana deslizante en memoria.
 */
public class RateLimitInterceptor implements HandlerInterceptor {

    private static final long LIMPIEZA_INTERVALO_MS = 60_000L;

    private final int maxSolicitudes;
    private final long ventanaMillis;
    private final Map<String, Deque<Long>> registros = new ConcurrentHashMap<>();
    private final ObjectMapper objectMapper;
    private volatile long ultimaLimpieza = System.currentTimeMillis();

    public RateLimitInterceptor(int maxSolicitudes, long ventanaSegundos, ObjectMapper objectMapper) {
        this.maxSolicitudes = Math.max(1, maxSolicitudes);
        this.ventanaMillis = Math.max(1, ventanaSegundos) * 1000L;
        this.objectMapper = objectMapper;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        if (!"POST".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        long ahora = System.currentTimeMillis();
        limpiarSiCorresponde(ahora);

        String clave = clave(request);
        Deque<Long> marcas = registros.computeIfAbsent(clave, k -> new ArrayDeque<>());

        synchronized (marcas) {
            while (!marcas.isEmpty() && ahora - marcas.peekFirst() >= ventanaMillis) {
                marcas.pollFirst();
            }
            if (marcas.size() >= maxSolicitudes) {
                escribirLimite(response, request);
                return false;
            }
            marcas.addLast(ahora);
        }
        return true;
    }

    private String clave(HttpServletRequest request) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated()) {
            return authentication.getName();
        }
        return request.getRemoteAddr();
    }

    private void limpiarSiCorresponde(long ahora) {
        if (ahora - ultimaLimpieza < LIMPIEZA_INTERVALO_MS) {
            return;
        }
        ultimaLimpieza = ahora;
        registros.entrySet().removeIf(entrada -> {
            Deque<Long> marcas = entrada.getValue();
            synchronized (marcas) {
                return marcas.isEmpty() || ahora - marcas.peekLast() >= ventanaMillis;
            }
        });
    }

    private void escribirLimite(HttpServletResponse response, HttpServletRequest request) throws Exception {
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        ApiError error = new ApiError(
                Instant.now(),
                HttpStatus.TOO_MANY_REQUESTS.value(),
                "Too Many Requests",
                "Demasiadas solicitudes. Espera un momento e intenta de nuevo.",
                request.getRequestURI()
        );
        objectMapper.writeValue(response.getWriter(), error);
    }
}
