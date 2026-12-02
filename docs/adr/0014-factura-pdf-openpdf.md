# ADR 0014 — Librería de factura PDF

- **Estado:** Aceptado (Phase B)
- **Fecha:** 2026-12-02
- **Decisores:** Implementación de Fase B sobre ADR 0006

## Contexto

`SPEC-pos-core.md` deja la librería PDF como decisión abierta. La factura V1 es interna (no
facturación electrónica) y debe generarse desde el backend con datos de la venta.

## Decisión

Se usa **OpenPDF 1.3.39** (`com.github.librepdf:openpdf`).

- Licencia LGPL/MPL compatible con uso interno.
- API estable de `Document`/`PdfWriter`, sin dependencias nativas.
- Ligera frente a suites completas de reportería.

## Consecuencias

- El PDF se genera en memoria y se sirve por `GET /api/ventas/{id}/factura`.
- El formato es una base interna; la facturación electrónica DIAN queda fuera de V1.
- Si se requiere firma o numeración fiscal, se evaluará otro proveedor en V2.
