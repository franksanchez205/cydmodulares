# ADR 0005 — Normalizar detalle de ventas en V1

- **Estado:** Aceptado (Phase 0)
- **Fecha:** 2026-12-02
- **Decisores:** Usuario (confirmación "continua" sobre recomendación)

## Contexto

`constitucion.md` señala que `ventas.productos` en JSON debe evolucionar a `detalle_ventas` para integridad referencial y consultas analíticas/JPA. `SPEC-pos-core.md` tenía abierta la decisión.

## Decisión

Normalizar el detalle de ventas en **V1** mediante tabla `detalle_ventas`.

Estructura base:
- `detalle_ventas(id, id_venta, id_producto, cantidad, precio_unitario, subtotal)`
- FK `id_venta -> ventas(id)`
- FK `id_producto -> productos(id)`

## Consecuencias

### Positivas
- Integridad referencial real.
- Consultas/reportes simples y eficientes.
- Menos deuda técnica al iniciar.

### Negativas
- Mayor trabajo inicial de modelo/migración/servicio.
- Requiere transacción cuidadosa al crear/editar/anular venta.

## Reglas

- `cantidad > 0`, `precio_unitario >= 0`, `subtotal = precio_unitario * cantidad`.
- Crear/editar/anular venta y sus detalles en la misma transacción.
- No depender de JSON para lógica de negocio V1.