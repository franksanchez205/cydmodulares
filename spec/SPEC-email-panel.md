# Spec: Email Panel — V1

**Estado:** Implementado (Fase C)  
**Módulo:** `email-panel`  
**Depende de:** `platform-shell`  
**Fuente:** `agente.md`

## Objective

Integrar un panel de correos dentro de la misma base del proyecto para enviar correos vía SendGrid, consultar historial/auditoría y exponer estado operativo, usando la autenticación y convenciones de la plataforma.

**Usuarios:** roles autorizados por RBAC (ADR 0003): Administrador (enviar + historial + config), Especial (enviar + historial); Vendedor denegado.

**Éxito:** un usuario autorizado puede enviar un correo, ver resultado, y el sistema registra auditoría.

## Tech Stack

- Backend: Java 17, Spring Boot 3.2.x, Spring Web/Security/Data JPA
- Email: SendGrid API v3 (`sendgrid-java`)
- DB: MySQL (prod/dev) o H2 solo para pruebas locales aisladas; decisión por ADR.
- Frontend: Angular, Reactive Forms, HttpClient.
- Pruebas: JUnit 5, Mockito, MockMvc.

## Commands

```bash
cd backend
mvn clean test
mvn spring-boot:run

cd frontend
npm ci
npm test
npm run build
```

## Project Structure

```text
backend/src/main/java/com/cydmodulares/platform/email/
  controller/
  service/        # SendGridEmailService, PersistingEmailService
  repository/
  model/          # EmailLog
  dto/
  config/
frontend/src/app/email-panel/
  components/
  services/
  models/
```

## Code Style

```java
public record EmailRequest(
  @NotBlank @Email String to,
  @NotBlank String toName,
  @NotBlank String subject,
  @NotBlank String message
) {}

public record EmailResponse(boolean success, String message) {}
```

Convenciones: validación en DTO; errores 400/502/500 según contrato; no loguear secretos ni contenido sensible innecesario.

## Testing Strategy

- **Unit:** validación request, mapeo SendGrid, manejo de errores 401/403/400 de proveedor -> 502.
- **Integration:** endpoint `POST /api/emails` persiste `EmailLog` y responde contrato.
- **Frontend:** validación formulario, estados loading/success/error.
- **Smoke:** `/api/emails/health`.

## Boundaries

- **Always:** validar email/campos/longitudes; usar rutas relativas en frontend integrado; registrar auditoría; secretos por env vars.
- **Ask first:** permitir HTML libre sin sanitización, adjuntos, envío masivo, plantillas dinámicas avanzadas.
- **Never:** exponer `SENDGRID_API_KEY`, registrar API keys, confiar en CORS como seguridad, permitir envío anónimo sin auth (salvo decisión explícita).

## Contract

### `POST /api/emails`
Request:
```json
{
  "to": "destinatario@example.com",
  "toName": "Nombre Destinatario",
  "subject": "Asunto",
  "message": "<p>Contenido</p>"
}
```
Responses: `200` enviado/aceptado, `400` validación, `401/403` auth/RBAC, `502` fallo SendGrid, `500` error interno.

### `GET /api/emails/health`
`200 {"status":"ok"}`

### `GET /api/emails/logs` (integración plataforma)
Listado paginado/filtrado para panel; RBAC requerido. Campos mínimos: id, to, subject, status, providerId/error, createdAt, createdBy.

### `POST /api/ventas/{id}/factura/email` (integración POS, ADR 0015)
Solo `ADMINISTRADOR`. Genera el PDF de la venta y lo adjunta al correo.
Request:
```json
{
  "to": "cliente@example.com",
  "toName": "Nombre Cliente",
  "message": "Mensaje opcional"
}
```
Responses: `200` enviado, `400` validación, `401/403` auth/RBAC, `404` venta inexistente, `429` límite, `502` fallo SendGrid. El adjunto se limita a la factura PDF; no se aceptan archivos arbitrarios.

## Environment Variables

| Variable | Requerida | Uso |
|---|---:|---|
| `SENDGRID_API_KEY` | Sí | API key SendGrid |
| `SENDGRID_FROM` | Sí | Remitente verificado |
| `SENDGRID_FROM_NAME` | No | Nombre remitente |
| `EMAIL_PROVIDER` | No | Default `sendgrid` |

## Success Criteria

- [x] Usuario autorizado puede enviar correo desde panel integrado.
- [x] Request inválido responde `400` con `ApiError`.
- [x] Error de SendGrid responde `502` sin exponer secretos.
- [x] Cada intento crea registro en auditoría (`EmailLog`) con estado.
- [x] Panel muestra historial de envíos con filtros básicos.
- [x] Endpoint de health responde `200`.

## Out of Scope (Deferred)

- Campañas masivas / marketing automation — V2.
- Adjuntos arbitrarios, plantillas ricas complejas — V2 (el PDF de factura es la excepción V1, ADR 0015).
- Inbox/recepción de correos — V2.

## Open Questions

- [x] Roles email definidos por ADR 0003: Admin (enviar+historial+config), Especial (enviar+historial), Vendedor (denegado).
- [x] `message` permite texto plano o HTML sanitizado server-side con allowlist segura; HTML crudo libre prohibido (ADR 0007, 2026-12-02).
- [x] Historial V1 guarda metadatos/estado, no cuerpo completo del mensaje (ADR 0008, 2026-12-02).