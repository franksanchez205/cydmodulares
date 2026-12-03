# Smoke Web - Verificación local

Fecha: 2026-12-03 (local)
Entorno: backend `spring-boot:test-run` perfil `test` (H2), puerto `8083`; frontend Angular dev server `127.0.0.1:4300` con `apiBaseUrl` temporal a `http://localhost:8083/api`; bootstrap admin `admin/Password123*`.

## Resultados

| Flujo | Resultado | Evidencia |
|---|---|---|
| Login UI | OK - redirige a `/panel` | `smoke2-after-login.png` (captura Playwright local) |
| Agente IA UI | OK - respuesta grounded `local-rag` con citas visibles | `smoke2-agente.png`, `smoke2-agente-chat.png` |
| POS/Ventas UI | OK - historial muestra venta `#10001` | `smoke3-ventas.png` |
| Factura PDF UI | OK - descarga PDF | `smoke3-factura.pdf` (1699 bytes) |
| Enviar factura por correo UI | OK flujo UI; error esperado `SendGrid no está configurado` | `smoke3-email-modal.png`, `smoke3-email-result.png` |
| Panel correos UI | OK - historial muestra intentos FALLIDO con detalle SendGrid no configurado | `smoke3-correos.png` |
| Navegación interna | OK - `/pos`, `/correos`, `/agente` por sidebar | smoke Playwright |

## Verificación API previa (misma sesión backend test/H2)

- `POST /api/auth/login` admin: OK.
- `GET /api/agente/health`: `ok`; `POST /api/agente/chat`: grounded, provider `local-rag`, citas.
- Flujo POS: categoría/cliente/producto/venta creados; `GET /api/ventas/{id}/factura` PDF 1691 bytes.
- `POST /api/ventas/{id}/factura/email`: 502 esperado sin SendGrid.
- `GET /api/emails/health`: 200.

## Bloqueos para smoke en entorno real

- Puerto `8080` ocupado por `httpd.exe` (PID 3972, PEMHTTPD-x64 según sesión previa).
- MySQL local en `3306` (`mysqld.exe` PID 4920) sin credenciales conocidas en entorno; `root` sin password/root rechazado.
- Docker Desktop no disponible (`docker ps` falla contra pipe).
- SendGrid no configurado (`SENDGRID_API_KEY`/`SENDGRID_FROM` ausentes) - no se pudo validar envío real.

## Pendiente para cierre de despliegue web real

1. Liberar/definir puerto backend o proxy y CORS coherente.
2. Proveer credenciales MySQL o levantar Docker Compose (`docker/compose.yml`).
3. Configurar secretos: `JWT_SECRET`, bootstrap admin, `SENDGRID_*` si se prueba correo real.
4. Repetir smoke UI/API contra entorno real y registrar evidencia.
