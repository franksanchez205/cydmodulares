# ADR 0012 — Baja lógica de usuarios

- **Estado:** Aceptado (Phase A)
- **Fecha:** 2026-12-02
- **Decisores:** Implementación de Fase A sobre ADR 0003 y ADR 0008

## Contexto

El módulo de usuarios necesita "eliminar" cuentas, pero las ventas, los correos y la auditoría
referencian al usuario que ejecutó cada operación. Un borrado físico rompería esas referencias o
dejaría registros huérfanos.

## Decisión

La eliminación de usuarios es **lógica**:

- `DELETE /api/usuarios/{id}` marca `estado = 0` (inactivo); no borra la fila.
- Una cuenta inactiva no puede autenticarse (`CustomUserDetailsService` la marca `disabled`).
- La cuenta conserva nombre, usuario, perfil e historial de último acceso.
- Un administrador no puede desactivar su propia cuenta.
- El sistema impide dejar la plataforma sin al menos un administrador activo.

## Consecuencias

- La auditoría de POS, correos y agente mantiene referencias válidas.
- Reactivar una cuenta es un cambio de estado, no un alta nueva.
- El identificador `usuario` es inmutable porque es la identidad usada en login y auditoría.
- No existe purga física en V1; si se requiere en V2, debe definir anonimización y retención.
