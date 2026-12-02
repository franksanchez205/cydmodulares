# ADR 0002 — Frontend y backend separados

- **Estado:** Aceptado
- **Fecha:** 2026-12-02
- **Decisores:** Usuario (confirmado en sesión)
- **Supersede parcialmente:** aspecto de despliegue embebido descrito en `agente.md` para la base integrada.

## Contexto

`agente.md` describe Angular embebido en `static/` de Spring Boot (un solo artefacto, sin CORS). Durante Phase 0, se definió la estrategia de despliegue para la plataforma integrada.

## Decisión

El **frontend (Angular)** y el **backend (Spring Boot)** se desarrollan y despliegan como **artefactos separados**.

- Frontend: SPA Angular desplegada de forma independiente.
- Backend: API REST Spring Boot desplegada de forma independiente.
- Comunicación: HTTP(S) por API base configurable por entorno (`environment.*.ts` / env vars).
- Producción: CORS controlado explícitamente en backend (orígenes permitidos por configuración).
- Desarrollo local: frontend y backend en puertos separados; CORS habilitado solo para origen dev.

## Consecuencias

### Positivas
- Independencia de despliegue y escalado.
- Ciclos de release separados por capa.
- Mejor encaje para equipos/frontend pipeline independiente.

### Negativas / Riesgos
- Mayor configuración operativa (CORS, URLs, entornos, auth cookies/headers).
- Riesgo de drift entre contratos frontend/backend; mitigar con OpenAPI/contratos y tests.
- Necesidad de definir estrategia de CSRF/auth (JWT en header Authorization, stateless).

## Reglas

- API base nunca hardcodeada; usar configuración por entorno.
- CORS en lista blanca por entorno; nunca `*` con credenciales.
- Mantener JWT stateless en `Authorization: Bearer <token>`.
- Contratos de API documentados y versionados.