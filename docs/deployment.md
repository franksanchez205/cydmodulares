# Despliegue productivo — Cloudflare Pages + Render (Docker) + SendGrid

Arquitectura de despliegue de CYD Modulares. El frontend Angular se sirve como sitio estático en la red de Cloudflare; la API Spring Boot corre en un contenedor Docker en Render; el envío de correo se delega a SendGrid. La persistencia vive en PostgreSQL gestionado por Render.

## 1. Diagrama de flujo

```mermaid
flowchart LR
    U["Navegador"] -->|"HTTPS · assets SPA"| CF["Cloudflare Pages<br/>Angular 20 (estático)"]
    CF -->|"fetch HTTPS /api/**<br/>Authorization: Bearer JWT"| R["Render Web Service<br/>Docker · Spring Boot 3.2"]
    R -->|"HTTPS API v3<br/>SENDGRID_API_KEY"| SG["SendGrid"]
    SG -->|"entrega"| D["Destinatario"]
    R -->|"JDBC"| PG[("PostgreSQL<br/>Render")]
```

```text
[Navegador]
    │  HTTPS (index.html + JS/CSS)
    ▼
[Cloudflare Pages] ── Angular SPA ──► fetch /api/** (HTTPS + JWT)
                                            │
                                            ▼
                                  [Render · Docker · Spring Boot]
                                            │            │
                              API v3 HTTPS  │            │ JDBC
                                            ▼            ▼
                                      [SendGrid]   [PostgreSQL]
                                            │
                                            ▼
                                     [Destinatario]
```

| Componente | Responsabilidad | Configuración |
|---|---|---|
| Cloudflare Pages | Sirve la SPA, aplica cache CDN, fallback de rutas y cabeceras de seguridad | `frontend/public/_redirects`, `frontend/public/_headers`, `frontend/wrangler.toml` |
| Render Web Service | Ejecuta la API, valida JWT/RBAC, persiste datos y habla con SendGrid | `Dockerfile`, `render.yaml` |
| Render PostgreSQL | Persistencia transaccional del POS, correos y auditoría IA | `databases` en `render.yaml`, esquema V1 en `database/schema.sql` aplicado una vez |
| SendGrid | Entrega del correo transaccional | `SENDGRID_API_KEY`, `SENDGRID_FROM` en Render |

## 2. Los 5 principios clave

1. **Estático en el borde, estado en el contenedor.** Angular se publica como artefacto inmutable en Cloudflare Pages; toda regla de negocio, transacción y persistencia vive en la API Spring Boot en Render. Los releases de frontend y backend son independientes (ADR 0002).
2. **Cero secretos en el navegador.** `SENDGRID_API_KEY`, `JWT_SECRET`, credenciales de base de datos y llaves del LLM existen solo como variables de entorno en Render. El bundle de Angular únicamente conoce la URL pública de la API.
3. **Un contrato HTTP único con JWT stateless.** Toda ruta `/api/**` exige `Authorization: Bearer <token>`, salvo `POST /api/auth/login`, `GET /api/emails/health` y `GET /api/agente/health`. No hay cookies de sesión ni estado en el servidor.
4. **CORS de lista blanca y HTTPS de extremo a extremo.** Render solo acepta los orígenes exactos de Cloudflare Pages configurados en `CORS_ALLOWED_ORIGINS`; nunca `*`. Cloudflare y Render terminan TLS y Pages añade CSP, HSTS y `X-Frame-Options: DENY`.
5. **Despliegue declarativo y salud verificable.** La imagen se construye con el Dockerfile multi-stage del backend; `render.yaml` define servicio, base de datos y variables; el esquema V1 idempotente se aplica una vez sobre PostgreSQL y Render consulta `/api/emails/health` antes de dar el despliegue por bueno.

## 3. Artefactos incluidos

| Archivo | Propósito |
|---|---|
| `Dockerfile` | Imagen backend-only, build multi-stage Maven 3.9 + JRE 17 desde la raíz del repo |
| `.dockerignore` | Excluye frontend, documentación, `target` y entornos del contexto |
| `render.yaml` | Blueprint: web service Docker, PostgreSQL y variables de entorno |
| `frontend/public/_redirects` | Fallback SPA: cualquier ruta devuelve `index.html` |
| `frontend/public/_headers` | CSP, HSTS y cabeceras de seguridad de Pages |
| `frontend/wrangler.toml` | Proyecto Pages y directorio de salida del build |
| `frontend/src/environments/environment.ts` | URL de API productiva (`https://cydmodulares-api-latest.onrender.com/api`) |
| `database/schema.sql` | Esquema V1 idempotente (`CREATE TABLE IF NOT EXISTS`), aplicado una vez |

## 4. Variables de entorno en Render

| Variable | Origen | Uso |
|---|---|---|
| `DB_HOST`, `DB_PORT`, `DB_NAME` | Render PostgreSQL | Componen la URL JDBC por defecto en `application.properties` |
| `DB_USER`, `DB_PASSWORD` | Render PostgreSQL | Credenciales JDBC |
| `DB_URL` | Opcional | Sobrescribe la URL compuesta (por ejemplo, conexión externa) |
| `JWT_SECRET` | Generado por Render | Firma HS256; mínimo 32 bytes |
| `CORS_ALLOWED_ORIGINS` | Manual | Dominio(s) de Cloudflare Pages, separados por coma |
| `SENDGRID_API_KEY` | Manual | API key con permiso Mail Send |
| `SENDGRID_FROM` | Manual | Remitente verificado en SendGrid |
| `SENDGRID_FROM_NAME` | Blueprint | Nombre visible del remitente |
| `RESET_LINK_BASE_URL` | Blueprint / Manual | Base pública del enlace de recuperación (`https://cydmodulares.pages.dev`) |
| `RESET_TOKEN_TTL_MINUTES`, `RESET_RATE_VENTANA_MINUTOS`, `RESET_RATE_MAX_POR_CUENTA`, `RESET_RATE_MAX_POR_IP` | Opcional | Vigencia del token y límites por cuenta/IP (30 min, 15 min, 3, 10) |
| `LLM_PROVIDER` | Blueprint (`local`) | `local`, `gemini`, `openai` o `anthropic`; con `local` la respuesta es extractiva en prosa, para conversación generativa usar `gemini` |
| `LLM_API_KEY`, `LLM_MODEL`, `LLM_BASE_URL` | Manual | Proveedor LLM; vacíos con `local` |
| `WEB_SEARCH_ENABLED` | Blueprint (`true`) | Habilita consultas web explícitas del agente |
| `WEB_SEARCH_PROVIDER` | Blueprint (`wikipedia`) | `wikipedia` (sin API key) o `tavily` |
| `WEB_SEARCH_API_KEY` | Manual | Requerida solo con `tavily` |
| `WEB_SEARCH_MAX_RESULTADOS`, `WEB_SEARCH_TIMEOUT_SECONDS` | Opcional | Resultados por consulta y timeout HTTP (4 / 6 s) |
| `APP_BOOTSTRAP_ADMIN_*` | Blueprint + secreto | Crea el administrador inicial en el primer arranque; `APP_BOOTSTRAP_ADMIN_EMAIL` es opcional y habilita su recuperación |
| `PORT` | Render | Puerto HTTP inyectado; `application.properties` lo respeta |
| `JAVA_TOOL_OPTIONS` | Blueprint | Límite de memoria del contenedor |

> La imagen del backend contiene solo el JAR. El RAG arranca con `BuiltInKnowledge`; para indexar los documentos del repositorio, extienda el Dockerfile para copiarlos y defina `AI_DOCS_PATHS` con sus rutas.

## 5. Puesta en marcha

### 5.1 Backend y base de datos en Render

1. Subir el repositorio a GitHub.
2. En Render: **New → Blueprint**, seleccionar el repositorio y aplicar `render.yaml`.
   El nombre `cydmodulares-api` debe estar disponible; si Render lo rechaza por colisión, use otro nombre y actualice `environment.ts`, `_headers` y las URLs de esta guía.
3. En Render → base de datos `cydmodulares-db` → **Connect**, copiar la *External Connection String* y aplicar el esquema V1 una sola vez:
   ```bash
   psql "<external-connection-string>" -f database/schema.sql
   ```
   Si `psql` exige SSL y la cadena no lo incluye, agregue `?sslmode=require`. Hibernate arranca con `ddl-auto=validate`; hasta que el esquema exista el servicio queda unhealthy. Después de aplicarlo, ejecutar **Manual Deploy → Deploy latest commit** (o **Restart**) en el servicio.
4. Completar las variables marcadas con `sync: false`:
   - `SENDGRID_API_KEY` y `SENDGRID_FROM` (remitente previamente verificado en SendGrid).
   - `RESET_LINK_BASE_URL` con la URL pública de la SPA para que los enlaces de recuperación apunten al frontend.
   - `APP_BOOTSTRAP_ADMIN_PASSWORD` con una contraseña fuerte y única; `APP_BOOTSTRAP_ADMIN_EMAIL` si el administrador inicial debe poder recuperar acceso.
   - `CORS_ALLOWED_ORIGINS` puede dejarse temporalmente vacío y cerrarse en el paso 5.3.
   - `LLM_API_KEY` solo si `LLM_PROVIDER` deja de ser `local`.
5. Confirmar el health check:
   ```bash
   curl -fsS https://cydmodulares-api-latest.onrender.com/api/emails/health
   # {"status":"ok"}
   ```

### 5.2 Frontend en Cloudflare Pages

1. En Cloudflare: **Workers & Pages → Create → Pages → Connect to Git**.
2. Configurar el proyecto:
   - Root directory: `frontend`
   - Build command: `npm ci && npm run build`
   - Build output directory: `dist/cydmodulares-ui/browser`
   - Variable de entorno: `NODE_VERSION=22`
3. Desplegar. La URL queda como `https://cydmodulares.pages.dev` (o el nombre elegido; si cambia, ajustar `environment.ts`, `_headers` y `render.yaml`).

Alternativa por CLI:

```bash
cd frontend
npm ci
npm run build
npx wrangler pages deploy dist/cydmodulares-ui/browser --project-name cydmodulares
```

### 5.3 Cerrar CORS

En Render → servicio `cydmodulares-api` → **Environment**, definir:

```text
CORS_ALLOWED_ORIGINS=https://cydmodulares.pages.dev
```

Agregar dominios propios o previews separados por coma. Guardar para reiniciar el servicio.

### 5.4 Primer acceso

Con `APP_BOOTSTRAP_ADMIN_ENABLED=true`, el backend crea el usuario `admin` en el primer arranque si no existe. Iniciar sesión en Pages con `admin` y `APP_BOOTSTRAP_ADMIN_PASSWORD`, y rotar la contraseña desde **Usuarios** si corresponde.

### 5.5 SendGrid

- Verificar el remitente en **Settings → Sender Authentication** (Single Sender o dominio).
- Pegar la API key limpia, sin texto adicional del portapapeles (el error típico es `...Copied!`, que produce `502`).
- `SENDGRID_FROM` debe coincidir exactamente con el remitente verificado.

## 6. Verificación posterior al despliegue

```bash
# Salud del backend
curl -fsS https://cydmodulares-api-latest.onrender.com/api/emails/health

# Login y token
curl -fsS -X POST https://cydmodulares-api-latest.onrender.com/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"usuario":"admin","password":"<password>"}'

# Cabeceras de seguridad del frontend
curl -fsSI https://cydmodulares.pages.dev | grep -i -E 'content-security-policy|strict-transport-security'

# Fallback SPA: una ruta interna debe devolver index.html (200)
curl -fsSI https://cydmodulares.pages.dev/pos

# Imagen vigente: un JSON malformado responde 400 "Cuerpo de la solicitud inválido"
# (una imagen anterior responde 500 "Error interno del servidor")
curl -s -o - -w '\n%{http_code}\n' -X POST https://cydmodulares-api-latest.onrender.com/api/auth/login \
  -H 'Content-Type: application/json' -d '{"usuario": '
```

En la UI verificar: login, panel, POS, factura PDF, envío de factura por correo, panel de correos y agente IA con citas. En el agente, sostener dos o tres turnos seguidos para confirmar que el hilo conserva el contexto (por ejemplo «¿cuántas ventas hay?» y luego «¿y cuántas unidades se vendieron?»). En el agente, probar una consulta web explícita (por ejemplo «busca en internet tendencias de muebles modulares») y el resumen ejecutivo de administrador con `POST /api/agente/resumen-ejecutivo`.

## 7. Diagnóstico

| Síntoma | Causa probable | Acción |
|---|---|---|
| Error CORS en el navegador | Origen ausente o con barra final | Usar el origen exacto (`https://…pages.dev`) en `CORS_ALLOWED_ORIGINS` y reiniciar |
| `502` al enviar correo | API key inválida o remitente no verificado | Revisar logs de Render y SendGrid; recargar la key |
| Falla `ddl-auto=validate` | Esquema no aplicado | Ejecutar `psql "<external-connection-string>" -f database/schema.sql` y reiniciar el servicio |
| `404` al recargar una ruta Angular | Falta el fallback SPA | Verificar `frontend/public/_redirects` en el build publicado |
| Primera petición lenta | Suspensión del plan free de Render | Esperar el cold start o pasar a plan pago |
| Base de datos free vencida | Política de Render para PostgreSQL free | Exportar datos y migrar a un plan pago |
| CSP bloquea la API | Host distinto al declarado | Actualizar `connect-src` en `_headers` y redeploy de Pages |

## 8. Cambios de nombre o dominio

Si el servicio de Render o el proyecto de Pages cambian de nombre, actualizar en el mismo cambio: `frontend/src/environments/environment.ts` (URL de API), `frontend/public/_headers` (`connect-src`) y `CORS_ALLOWED_ORIGINS` en Render. Mantener los tres valores alineados evita errores de CORS y CSP.
