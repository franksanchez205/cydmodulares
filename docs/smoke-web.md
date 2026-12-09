# Smoke Web - Verificación

## 2026-12-09 - Informes de negocio desplegados en producción

Entorno: Cloudflare Pages `https://cydmodulares.pages.dev` y Render `https://cydmodulares-api-latest.onrender.com` (imagen `f2001s/cydmodulares-api:latest`).

| Verificación | Resultado | Evidencia |
|---|---|---|
| Deploy en Render | OK - `dep-dcceo27f3r2c73falmdg`, «Deploy succeeded», origen `4ca0295` = `sha256:4ca02955…` (imagen `67a8e5d2…` con el ajuste de intención) | Dashboard Render |
| Salud del agente | OK - `GET /api/agente/health` 200 `{"status":"ok"}` | `curl` |
| Salud de correos | OK - `GET /api/emails/health` 200 `{"status":"ok"}` | `curl` |
| SPA productiva | OK - `/` y `/agente` 200, CSP y `no-referrer` presentes | `curl` |
| CORS Pages→Render | OK - preflight 200 con `Access-Control-Allow-Origin: https://cydmodulares.pages.dev` | `curl` |
| Protección del chat | OK - `POST /api/agente/chat` sin token responde 401 con CORS correcto | `curl` |
| Arranque del backend | OK - Tomcat en `:10000`, `Started PlatformApplication in 116s`, «Your service is live», sin errores de arranque | Logs de Render |
| Smoke autenticado E2E | Pendiente - requiere sesión con el admin productivo | Bloqueado |

La imagen base pasó el smoke local de las cuatro áreas (`local-negocio`) y de la pregunta de uso (`local-rag`); el redeploy añade el reconocimiento de preguntas naturales de ventas («cuánto vendimos», «cuánto hemos vendido») con dos pruebas nuevas (142 backend en total) y coincide con el amd64 publicado. El recorrido autenticado en producción queda pendiente porque la contraseña del admin productivo la introduce el usuario y no está disponible para el agente.

## 2026-12-09 - Informes de negocio por consulta (agente)

Entorno: backend local en `:8085` (PostgreSQL 18, Gemini vía `.env`) y frontend dev en `:4300` con `apiBaseUrl` temporal a `:8085` (revertido al terminar).

| Flujo | Resultado | Evidencia |
|---|---|---|
| «cuántos clientes tenemos registrados» | OK - informe de clientes, `gemini`, cita «Datos operativos (en vivo)» | Salida del script API |
| «informe de inventario» | OK - solo sección de inventario (sin sección de ventas); 8 unidades, 1 SKU | Salida del script API y UI |
| «cómo van las ventas de este mes» | OK - informe de ventas del mes, total 357,00 | Salida del script API |
| «cuál es el estado de los correos» | OK - informe de correos, sin direcciones de destinatarios | Salida del script API |
| «cómo registro una venta» | OK - ruta documental con citas (`SPEC-pos-core.md`, ADR 0013, constitución) | Salida API y UI |
| Auditoría `ai_query_logs` | OK - las cuatro consultas de negocio registran `Datos operativos` como cita; la de uso registra citas documentales | `GET /api/agente/logs` |
| UI agente: informe de inventario | OK - `gemini`, cita «Datos operativos · Consulta autorizada según tu perfil» | `target/ui-informe-inventario.png` |
| UI agente: pregunta de uso | OK - `gemini` con 4 citas documentales | `target/ui-agente-390.png` |
| Responsive 390 px | OK - sin desborde horizontal | Smoke Playwright |
| Consola del navegador | OK - 0 errores | Smoke Playwright |

Hallazgo corregido: «in**venta**rio» activaba el área de ventas por coincidencia de subcadena; la detección de ventas usa ahora límite de palabra (`\bventas?\b`) y «informe de inventario» produce solo esa sección.

Suite backend completa: 27 suites / 140 pruebas en 0 fallos. Capturas en `backend/target/ui-*.png` (no versionadas). Scripts de smoke en `backend/target/` (no versionados).

## 2026-12-08 - Smoke local UI del agente y resumen ejecutivo

Entorno: backend local en `:8085` (PostgreSQL 18, Gemini configurado vía `.env`) y frontend dev en `:4300` con `apiBaseUrl` temporal a `:8085`. Esquema V1 reaplicado con `psql` (idempotente) para crear `password_reset_tokens`.

| Flujo | Resultado | Evidencia |
|---|---|---|
| Login admin UI | OK - redirige a `/panel` | `cyd-smoke2-panel.png` |
| Chat RAG del proyecto | OK - respuesta `gemini` con citas documentales | `cyd-smoke2-agente-chat.png` |
| Consulta web explícita | OK - proveedor `gemini+web`, fuentes con URL HTTP | `cyd-smoke2-agente-web.png` |
| Guardrail de datos personales | OK - `guardrail-web`, responde «No envío…» sin buscar | Smoke Playwright |
| Resumen ejecutivo | OK - período, proveedor, consolidado y análisis desplegables | `cyd-smoke2-resumen.png` |
| Responsive móvil (390 px) | OK - sin desborde horizontal | `cyd-smoke2-agente-movil.png` |
| Consola del navegador | OK - 0 errores | Smoke Playwright |

Hallazgo corregido: la URL de Wikipedia incluía `prop=extracts|info` sin codificar y Java la rechazaba (`Illegal character in query`); ahora usa `prop=extracts%7Cinfo` con prueba de regresión en `WikipediaWebSearchClientTest`.

Capturas en `%TEMP%\cyd-smoke2-*.png`.

### Smoke integrado extendido (misma sesión)

Cubre todo lo integrado en la misma IA: datos operativos del POS, búsqueda web por frase y por checkbox, guardrail PII, resumen ejecutivo, RBAC en UI y API, salud de módulos y ciclo de vida de usuario temporal.

| Flujo | Resultado | Evidencia |
|---|---|---|
| Chat con datos operativos (ventas) | OK - `gemini`, cita «Datos oper» en la respuesta | Respuesta: «Hay 1 venta confirmada registrada en el sistema.» (correcta; la aserción de longitud del script dio `False` por ser respuesta breve, no por error) |
| Chat con datos operativos (inventario) | OK - `gemini`, cifras de stock citadas | Smoke Playwright |
| Web activada por frase explícita | OK - `gemini+web`, fuentes con URL | `cyd-smoke3-web-frase.png` |
| Web activada por checkbox con frase neutra | OK - `gemini+web` | `cyd-smoke3-web-checkbox.png` |
| Guardrail PII (teléfono) | OK - `guardrail-web`, no busca | Salida del script |
| Resumen ejecutivo (admin) | OK - renderizado en el mismo panel del agente | `cyd-smoke3-resumen.png` |
| RBAC UI | OK - sección de resumen oculta para vendedor | `cyd-smoke3-vendedor.png` |
| RBAC API | OK - `POST /api/agente/resumen-ejecutivo` devuelve 403 con vendedor | Salida del script |
| Salud de módulos | OK - `/api/ventas`, `/api/correos/logs`, `/api/usuarios` responden 200 | Salida del script |
| Usuario temporal | OK - creado (201) y eliminado (204) al final | Salida del script |
| Consola del navegador | OK - 0 errores | Smoke Playwright |

Auditoría en PostgreSQL (`ai_query_logs`): `gemini+web|7` y `gemini+web|8` para consultas web, `guardrail-web|0` para PII, `gemini|5` para RAG operativo y `gemini|0` para el resumen. Suite backend 27 suites / 131 pruebas en 0 fallos; frontend 11/11.

### Conversación natural (estilo asistente)

La comunicación pasó de respuestas telegráficas a conversación con continuidad, sin cambiar la estructura (misma página, endpoints y contratos):

- Prompt del sistema reescrito: tutea, usa el historial para seguimientos («eso», «y ahora»), responde en frases completas con el dato, su explicación y un siguiente paso o pregunta breve.
- El frontend envía los últimos 10 mensajes en `historial` (límite del DTO), con recorte automático para conversaciones largas.
- Con `LLM_PROVIDER=local` la respuesta sigue siendo extractiva, pero se redacta en prosa y ofrece continuar; se recomienda proveedor generativo (`gemini`/`openai`/`anthropic`) para el estilo conversacional completo.
- Copy del compositor ajustado a conversación («Enviar», «Cuéntame qué necesitas…», «El agente está pensando…»).

| Turno | Resultado |
|---|---|
| «Hola, ¿cómo van las ventas de este mes?» | `local-rag`, 991 caracteres: «Déjame revisar los datos en vivo…» + cifras + cierre |
| Seguimiento «¿Y cuánto fue el ingreso confirmado?» | `local-rag`, 651 caracteres y usa el historial |
| «Busca en la web tendencias de muebles modulares 2026» | `local-rag+web`, 3095 caracteres con fuentes y cierre |

Además, JSON malformado ahora responde 400 («Cuerpo de la solicitud inválido») en lugar de 500, con prueba de regresión. Suite backend 134 pruebas y frontend 11/11 en verde; bundle de Pages `main-ELWXP3SW.js`.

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
