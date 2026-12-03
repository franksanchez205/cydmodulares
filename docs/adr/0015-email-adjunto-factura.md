# ADR 0015 — Adjuntos de correo limitados a la factura PDF

**Estado:** Aceptado  
**Fecha:** 2026-12-02  
**Contexto:** SPEC-email-panel, SPEC-pos-core, tarea E1 (enviar factura por correo).

## Decisión

V1 permite un único tipo de adjunto: el PDF de la factura generada por el propio
sistema. El envío se expone en `POST /api/ventas/{id}/factura/email`, disponible
solo para `ADMINISTRADOR`.

El PDF se genera en memoria con `FacturaService`, se codifica en Base64 y se pasa
al `EmailSender` como `Adjunto(nombreArchivo, tipoContenido, contenidoBase64)`.
SendGrid lo envía con `disposition: attachment`.

No se aceptan adjuntos arbitrarios desde el cliente: el cuerpo del request solo
contiene destinatario, nombre y mensaje opcional. Esto evita usar la plataforma
como relay de archivos y mantiene el control del contenido generado.

## Consecuencias

- El historial (`email_logs`) sigue guardando solo metadatos, nunca el PDF ni el
  cuerpo del mensaje (ADR 0008).
- El límite de solicitudes cubre también este endpoint.
- Cualquier otro adjunto (contratos, imágenes, catálogos) requiere una decisión
  nueva y validación de tipo/tamaño.
