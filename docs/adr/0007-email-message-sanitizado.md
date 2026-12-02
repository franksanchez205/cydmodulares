# ADR 0007 — Mensajes de correo sanitizados

- **Estado:** Aceptado (Phase 0)
- **Fecha:** 2026-12-02
- **Decisores:** Usuario (confirmación "continua" sobre recomendación)

## Contexto

`agente.md` permite contenido HTML o texto en `message`. En un panel integrado multiusuario, HTML crudo libre introduce riesgo XSS, phishing interno y contenido no controlado.

## Decisión

V1 permitirá **texto plano** y **HTML sanitizado server-side** con allowlist segura.

- Sanitización obligatoria en backend antes de persistir/enviar.
- Allowlist básica: etiquetas de formato seguras (p, br, strong, em, ul, ol, li, a con href seguro, etc.); atributos mínimos.
- Bloqueado: `<script>`, `<iframe>`, `<object>`, `<embed>`, `on*`, `javascript:`, CSS peligroso, contenido remoto no permitido por política.

## Consecuencias

- Reduce riesgo de XSS/inyección de contenido.
- Requiere librería/política de sanitización y tests.
- Algunos HTML ricos no soportados en V1; plantillas avanzadas quedan para V1.1/V2.

## Reglas

- Nunca enviar HTML crudo sin sanitizar.
- Registrar resultado/estado, no secretos.
- Si sanitización elimina contenido peligroso, el sistema debe comportarse de forma segura y predecible (aceptar limpio o rechazar, según regla definida en implementación).