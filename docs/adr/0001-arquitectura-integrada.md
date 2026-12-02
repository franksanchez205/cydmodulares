# ADR 0001 — Arquitectura integrada en base única

- **Estado:** Propuesto
- **Fecha:** 2026-12-01
- **Decisores:** Pendiente revisión humana

## Contexto

El workspace contiene tres líneas documentales: POS (`constitucion.md`), envío de correo (`agente.md`) y LLM/RAG (`llm-integration/*`). El usuario solicitó integrar todo en la misma base del proyecto, con agente IA y panel para enviar correos.

## Decisión

Adoptar una **base única con arquitectura modular** (monorepo/monolito modular) con estas capacidades:

- `platform-shell`: seguridad, usuarios, layout, configuración.
- `pos-core`: dominio POS.
- `email-panel`: envío/auditoría de correos.
- `ai-agent`: asistente IA del proyecto con LLM configurable y RAG sobre fuentes del proyecto.

## Consecuencias

### Positivas
- Un solo producto, UX integrada, autenticación compartida.
- Menor duplicación de infraestructura y despliegue.
- Integraciones cruzadas posibles (factura por correo, IA con contexto POS).

### Negativas / Riesgos
- Mayor necesidad de disciplina de límites de módulo.
- Riesgo de acoplamiento si se omiten contratos internos.
- El alcance de IA puede crecer; debe limitarse al dominio del proyecto.

## Reglas

- No implementar sin spec aprobada.
- No exponer entidades JPA en API.
- Secretos por variables de entorno.
- IA solo accede a datos permitidos por RBAC.
- Cambios transaccionales en POS deben ser atómicos.