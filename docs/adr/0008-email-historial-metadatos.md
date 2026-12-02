# ADR 0008 — Historial de correos guarda metadatos, no cuerpo completo

- **Estado:** Aceptado (Phase 0)
- **Fecha:** 2026-12-02
- **Decisores:** Usuario (confirmación "continua" sobre recomendación)

## Contexto

El panel de correos requiere historial/auditoría. Guardar el cuerpo completo del mensaje aumenta riesgo de exposición de datos sensibles y volumen de almacenamiento.

## Decisión

En V1 el historial de correos guarda **metadatos y estado**, no el cuerpo completo del mensaje.

Campos mínimos: id, destinatario, nombre destinatario, asunto, estado, error/proveedor id, creado por, fecha/hora, tamaño/tipo contenido (opcional).

- No persistir `message` completo por defecto.
- Opcional V1.1: vista previa truncada/sanitizada solo para roles autorizados, con decisión explícita.

## Consecuencias

- Mejor privacidad y menor riesgo de fuga de datos.
- Auditoría suficiente para operación/soporte.
- No se puede reabrir el contenido exacto enviado desde historial en V1.

## Reglas

- No loguear cuerpo completo en logs de aplicación.
- Acceso al historial protegido por RBAC (ADR 0003).
- Cualquier cambio para almacenar cuerpo requiere ADR y revisión de privacidad/seguridad.