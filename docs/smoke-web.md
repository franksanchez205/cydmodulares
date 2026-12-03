# Smoke Web - Verificación

## 2026-12-03 - Smoke local real (PostgreSQL + Gemini, esta máquina)

Entorno real local:
- PostgreSQL 18 local, servicio `postgresql-x64-18`, DB `cydmodulares`, esquema aplicado desde `database/schema.sql`.
- Backend Spring Boot en `http://localhost:8085` (`LLM_PROVIDER=gemini`, `LLM_MODEL=gemini-2.5-flash`, SendGrid configurado vía `backend/.env` gitignored; secretos no commiteados).
- Frontend Angular dev server `http://127.0.0.1:4300` con `apiBaseUrl` temporal a `:8085` para smoke UI; luego restaurado a `:8080`.

### Resultados

| Flujo | Resultado | Evidencia |
|---|---|---|
| Login admin API | OK | `POST /api/auth/login` 200, token JWT |
| POS API (cat/cliente/producto/venta) | OK | Venta creada (`#10001`) con `items` |
| Factura PDF API | OK | `GET /api/ventas/1/factura` 200, 1693 bytes |
| Envío factura por correo API | OK | `POST /api/ventas/1/factura/email` 200 `ENVIADO`; `GET /api/emails/logs` registra `ENVIADO` |
| Agente IA API (Gemini) | OK | `POST /api/agente/chat` grounded, `provider=gemini`, con citas |
| Guardrail agente IA | OK | Consulta migratoria rechazada, `provider=guardrail`, `grounded=false` |
| Login UI | OK | `smoke-panel.png` |
| Agente IA UI | OK - respuesta Gemini con citas visibles | `smoke-agente-gemini.png` |
| POS UI | OK | `smoke-pos-real.png` |
| Correos UI | OK | `smoke-correos-real.png` |

Capturas Playwright locales en `%TEMP%\opencode\smoke-*.png`.

### Hallazgos / adaptaciones

- `8080` ocupado por `httpd.exe` PID 3972; smoke real ejecutado en `8085`.
- DB migrada a PostgreSQL en config/schema/compose; `backend/.env` contiene secretos locales y está ignorado por git.
- Gemini integrado en runtime IA (`GeminiLlmClient`); verificación focalizada: `GeminiLlmClientTest` + `LlmClientConfigTest` 6/0, `mvn -DskipTests package` OK.

## 2026-12-03 - Smoke local previo (test/H2, no despliegue real)

Entorno: backend `spring-boot:test-run` perfil `test` (H2), puerto `8083`; frontend Angular dev server `127.0.0.1:4300` con `apiBaseUrl` temporal a `http://localhost:8083/api`; bootstrap admin `admin/Password123*`.

### Resultados

| Flujo | Resultado | Evidencia |
|---|---|---|
| Login UI | OK - redirige a `/panel` | `smoke2-after-login.png` (captura Playwright local) |
| Agente IA UI | OK - respuesta grounded `local-rag` con citas visibles | `smoke2-agente.png`, `smoke2-agente-chat.png` |
| POS/Ventas UI | OK - historial muestra venta `#10001` | `smoke3-ventas.png` |
| Factura PDF UI | OK - descarga PDF | `smoke3-factura.pdf` (1699 bytes) |
| Enviar factura por correo UI | OK flujo UI; error esperado `SendGrid no está configurado` | `smoke3-email-modal.png`, `smoke3-email-result.png` |
| Panel correos UI | OK - historial muestra intentos FALLIDO con detalle SendGrid no configurado | `smoke3-correos.png` |
| Navegación interna | OK - `/pos`, `/correos`, `/agente` por sidebar | smoke Playwright |

### Bloqueos históricos (resueltos/parciales)

- Puerto `8080` ocupado por `httpd.exe` (PID 3972) - sigue ocupado; se usó `8085`.
- MySQL local sin credenciales conocidas - resuelto migrando a PostgreSQL local existente.
- Docker Desktop no disponible - compose actualizado a PostgreSQL, pendiente validar con Docker.
- SendGrid no configurado - resuelto en local real vía `backend/.env` (no commiteado).
