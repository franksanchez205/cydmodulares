# ADR 0009 — Agente IA V1 solo lectura con confirmación para acciones futuras

- **Estado:** Aceptado (Phase 0)
- **Fecha:** 2026-12-02
- **Decisores:** Usuario (confirmación "continua" sobre recomendación)

## Contexto

`SPEC-ai-agent.md` plantea si el agente solo lee datos o también ejecuta acciones (ej. enviar factura por correo). Las acciones write aumentan riesgo operativo y de seguridad.

## Decisión

V1 del agente IA será **solo lectura**.

- Puede consultar documentación/fuentes del proyecto y datos operativos permitidos por RBAC.
- No ejecuta acciones write (crear/editar/anular ventas, enviar correos, cambiar config).
- V2 puede habilitar acciones con confirmación explícita, auditoría y permisos específicos.

## Consecuencias

- Reduce riesgo de acciones indebidas.
- Simplifica seguridad y pruebas V1.
- Requiere UX clara: el agente puede sugerir acción, pero no ejecutarla.

## Reglas

- Toda respuesta con sugerencia de acción debe indicar que requiere ejecución manual por usuario autorizado.
- RBAC aplicado antes de retrieval y respuesta.
- Cualquier acción automatizada futura requiere ADR, confirmación explícita y audit log.