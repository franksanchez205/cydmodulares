# ADR 0006 — Factura PDF V1 interna (no fiscal electrónica)

- **Estado:** Aceptado (Phase 0)
- **Fecha:** 2026-12-02
- **Decisores:** Usuario (confirmación "continua" sobre recomendación)

## Contexto

`constitucion.md` define datos base de factura/comprobante PDF y numeración secuencial, pero no detalla requisitos fiscales electrónicos/DIAN. Se necesita cerrar V1 sin bloquear implementación.

## Decisión

V1 implementará **factura/comprobante PDF interno** (no factura electrónica fiscal DIAN), con numeración secuencial interna existente.

Contenido mínimo:
- Encabezado: CYD Modulares, NIT `901290432-1`, Armenia.
- Datos: número/código venta, fecha, cliente, vendedor, método de pago.
- Detalle: producto, cantidad, precio unitario, subtotal.
- Totales: neto, impuesto, total.
- Numeración: secuencial iniciando en `10001` si no hay ventas previas.

## Consecuencias

- Desbloquea implementación V1 del POS.
- No cumple por sí sola requisitos de facturación electrónica fiscal; eso requiere alcance específico.
- Cualquier requisito legal/fiscal adicional se maneja como cambio de spec/ADR (V1.1+).

## Reglas

- Etiquetar claramente como comprobante/factura interna si el negocio lo requiere.
- No afirmar cumplimiento DIAN/fiscal electrónico.
- Campos legales adicionales son “Ask first” antes de implementar.