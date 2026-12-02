# ADR 0004 — Impuesto configurable por configuración del sistema

- **Estado:** Aceptado (Phase 0)
- **Fecha:** 2026-12-02
- **Decisores:** Usuario (confirmación "continua" sobre recomendación)

## Contexto

`SPEC-pos-core.md` requiere definir si el impuesto es fijo, por venta o por configuración global/sistema. `constitucion.md` indica cálculo de impuesto sobre neto, pero no fija el mecanismo de configuración.

## Decisión

El impuesto será **configurable por configuración del sistema** (valor por defecto definido en configuración; aplicable a ventas según regla vigente).

- V1: un porcentaje/tasa de impuesto configurado a nivel sistema.
- La venta guarda el impuesto aplicado (`impuesto`, y preferible también tasa/porcentaje aplicado) para trazabilidad histórica.
- Cambios futuros de tasa no alteran ventas ya registradas.

## Consecuencias

- Permite ajustar IVA/impuesto sin redeploy.
- Requiere entidad/configuración de sistema y validación.
- Las ventas deben persistir el valor aplicado, no recalcular desde config actual.

## Reglas

- `impuesto >= 0`; tasa dentro de rango válido (ej. 0-100), validar en backend.
- `total = neto + impuesto`.
- Auditoría de cambios de configuración de impuesto (quién, cuándo, valor anterior/nuevo).