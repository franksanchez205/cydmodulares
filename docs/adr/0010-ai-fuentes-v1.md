# ADR 0010 — Fuentes RAG V1 del agente IA

- **Estado:** Aceptado (Phase 0)
- **Fecha:** 2026-12-02
- **Decisores:** Usuario (confirmación "continua" sobre recomendación)

## Contexto

`SPEC-ai-agent.md` requiere definir qué fuentes indexa V1: solo documentación o también datos POS en vivo.

## Decisión

V1 indexará **documentación y fuentes controladas del proyecto**, y permitirá **consultas read-only a datos POS en vivo** solo mediante servicios autorizados por RBAC (no indexación masiva libre de datos sensibles).

Fuentes V1:
- `constitucion.md`, `agente.md`, `README.md`, `docs/**`, `spec/**`, `tasks/**`, ADRs.
- Datos operativos POS/email solo por consultas en tiempo real autorizadas, cuando el usuario lo pida y tenga permiso (ej. stock/producto/venta), con auditoría.

## Consecuencias

- RAG útil desde el día 1 con fuentes controladas.
- Evita indexar datos sensibles/volátiles innecesariamente.
- Requiere capa de “tools/read models” con RBAC para datos en vivo.

## Reglas

- No indexar secretos, `.env`, tokens, PII sensible innecesaria.
- Toda consulta a datos en vivo pasa por RBAC y auditoría.
- Respuestas deben citar fuente documental o indicar origen “dato del sistema consultado en vivo”.