# ADR 0013 — Estado de venta y anulación lógica

- **Estado:** Aceptado (Phase B)
- **Fecha:** 2026-12-02
- **Decisores:** Implementación de Fase B sobre `constitucion.md` §3.4

## Contexto

La constitución exige editar y anular ventas revirtiendo el impacto en stock, contador de ventas
del producto y compras del cliente. El modelo original no define cómo representar una venta anulada
sin borrar el registro, y borrarlo rompería la trazabilidad y la numeración de facturas.

## Decisión

`ventas.estado` es un campo obligatorio con dos valores:

- `CONFIRMADA`: la venta impacta stock, ventas del producto y compras del cliente.
- `ANULADA`: la venta conserva su registro y número, pero su impacto fue revertido.

Reglas:

- Anular exige `estado = CONFIRMADA`; una venta ya anulada responde `409`.
- Anular revierte stock, `producto.ventas` y `cliente.compras`/`ultima_compra` en la misma transacción.
- Una venta anulada no puede editarse ni volver a anularse.
- Los códigos de venta no se reutilizan, aunque la venta sea anulada.

## Consecuencias

- La auditoría conserva todas las ventas y su numeración.
- Reportería debe excluir `ANULADA` de los totales operativos.
- El detalle de una venta anulada permanece visible para consulta y factura histórica.
