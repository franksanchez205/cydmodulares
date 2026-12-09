# Spec: Recuperación de contraseña por correo — V1

**Estado:** Implementado en V1 (2026-12-07) — sin revocación JWT por decisión de alcance  
**Módulo:** `auth`  
**Depende de:** `platform-shell`, `email-panel`  
**Fuente:** regla de negocio de la plataforma (recuperación de acceso sin intervención del administrador)

## Objective

Permitir que un usuario activo recupere su contraseña mediante un enlace de un solo uso
enviado a su correo registrado, sin revelar si la cuenta existe y sin intervención manual
del administrador.

**Usuarios:** Administrador, Especial y Vendedor con cuenta activa y correo registrado.

**Éxito:** el usuario solicita el enlace, recibe un correo, define una nueva contraseña
válida y las sesiones anteriores dejan de ser válidas. El sistema no filtra la existencia
de cuentas ni almacena tokens en claro.

## Alcance funcional

1. El usuario abre **¿Olvidaste tu contraseña?** desde el login.
2. Ingresa su correo y recibe siempre la misma confirmación genérica.
3. Si el correo pertenece a una cuenta activa, recibe un enlace con token de un solo uso.
4. El enlace abre una pantalla para definir la nueva contraseña (con confirmación).
5. Al guardar: se actualiza el hash BCrypt, se invalida el token usado y se revocan las
   sesiones JWT emitidas antes del cambio.
6. El usuario vuelve al login e ingresa con la nueva contraseña.

Flujos alternos:

- Correo inexistente, inactivo o sin correo registrado → misma respuesta genérica, sin envío.
- Token inválido, vencido o ya usado → `400` con mensaje genérico y opción de solicitar otro.
- Solicitudes repetidas → límite por IP y por cuenta, sin revelar existencia.
- Token reutilizado → rechazado; solo el último token emitido es válido.

## Reglas de negocio

| ID | Regla |
|---|---|
| RB-01 | La recuperación se identifica por **correo electrónico**, no por nombre de usuario. |
| RB-02 | La respuesta de solicitud es siempre `202` con el mismo cuerpo, exista o no la cuenta. |
| RB-03 | Solo cuentas con `estado = 1` y correo registrado reciben enlace; el resto se trata como inexistente. |
| RB-04 | El token es aleatorio de 256 bits (`SecureRandom`), codificado Base64 URL-safe. |
| RB-05 | El token se guarda **hasheado con SHA-256**; nunca en claro, ni en logs. |
| RB-06 | Vigencia de 30 minutos (configurable); un solo uso; al emitir uno nuevo se invalida el anterior. |
| RB-07 | La nueva contraseña cumple la política vigente: mínimo 8 y máximo 72 caracteres (BCrypt). |
| RB-08 | El cambio de contraseña actualiza `password_actualizada` y revoca JWT emitidos antes de ese instante. |
| RB-09 | El correo nunca incluye la contraseña, el nombre de usuario ni datos internos; solo enlace y vigencia. |
| RB-10 | Todo intento registra metadatos de auditoría (sin token ni contraseña). |
| RB-11 | Límite de solicitudes por IP y por cuenta; al excederse responde `429` sin datos de cuenta. |
| RB-12 | La edición de contraseña desde el panel de usuarios aplica la misma revocación de sesiones. |

## Tech Stack

- Java 17, Spring Boot 3.2.x, Spring Security, JWT (`jjwt 0.11.5`), BCrypt.
- PostgreSQL (Render) / PostgreSQL 16 local en Docker.
- Angular (SPA) con Reactive Forms y `LOCALE_ID` es-CO.
- Envío: `EmailSender` del módulo `email-panel` (SendGrid en producción).
- Pruebas: JUnit 5, Mockito, MockMvc, Playwright (E2E local).

## Commands

```bash
# Backend
cd backend
mvn clean test
mvn spring-boot:run

# Frontend
cd frontend
npm ci
npm test
npm run build

# Esquema local (Docker)
docker compose up -d db api
```

## Project Structure

```text
backend/src/main/java/com/cydmodulares/platform/
  auth/
    controller/AuthController.java          # + POST /password-reset/request|confirm
    service/PasswordResetService.java       # solicitud, validación, confirmación
    service/PasswordResetTokenService.java  # generación, hash, expiración
    model/PasswordResetToken.java
    repository/PasswordResetTokenRepository.java
    dto/PasswordResetRequest.java
    dto/PasswordResetConfirmRequest.java
  users/
    model/Usuario.java                      # + email, passwordActualizada
    dto/UsuarioRequest.java                 # + email obligatorio en creación
    dto/UsuarioResponse.java                # + email
  shared/security/
    JwtService.java                         # + claim `pwd`
    JwtAuthFilter.java                      # rechaza tokens previos al cambio
frontend/src/app/
  features/auth/
    forgot-password/forgot-password.page.ts|html|scss
    reset-password/reset-password.page.ts|html|scss
  app.routes.ts                             # rutas públicas /recuperar y /restablecer
  features/login/login.page.html            # enlace "¿Olvidaste tu contraseña?"
```

## Code Style

```java
public record PasswordResetRequest(@NotBlank @Email @Size(max = 150) String email) {}

public record PasswordResetConfirmRequest(
        @NotBlank String token,
        @NotBlank @Size(min = 8, max = 72) String password
) {}

@RestController
@RequestMapping("/api/auth/password-reset")
class PasswordResetController {
    @PostMapping("/request")
    ResponseEntity<Void> solicitar(@Valid @RequestBody PasswordResetRequest request) {
        service.solicitar(request.email());
        return ResponseEntity.accepted().build(); // siempre 202
    }
}
```

Convenciones: DTOs `record`, servicios `@Transactional` en mutaciones, `ApiError`
homogéneo, sin entidades en respuestas, correo despachado de forma asíncrona.

## Modelo de datos

```sql
-- usuarios: correo de contacto y versión de credencial
ALTER TABLE usuarios ADD COLUMN IF NOT EXISTS email VARCHAR(150);
ALTER TABLE usuarios ADD COLUMN IF NOT EXISTS password_actualizada TIMESTAMP;

CREATE UNIQUE INDEX IF NOT EXISTS ux_usuarios_email
    ON usuarios (LOWER(email))
    WHERE email IS NOT NULL;

CREATE TABLE IF NOT EXISTS password_reset_tokens (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id   BIGINT      NOT NULL REFERENCES usuarios (id) ON DELETE CASCADE,
    token_hash   CHAR(64)    NOT NULL UNIQUE,
    creado_en    TIMESTAMP   NOT NULL,
    expira_en    TIMESTAMP   NOT NULL,
    usado_en     TIMESTAMP,
    solicitado_ip VARCHAR(45)
);

CREATE INDEX IF NOT EXISTS ix_reset_tokens_usuario
    ON password_reset_tokens (usuario_id, usado_en);
```

Notas:

- `email` queda nullable para permitir la migración de cuentas existentes; las nuevas
  cuentas lo exigen. Una cuenta sin correo no puede recuperar contraseña.
- Se almacena el correo normalizado en minúsculas; el índice único es case-insensitive.
- `password_actualizada` inicia con `fecha_creacion` para cuentas existentes.
- Limpieza diaria de tokens vencidos hace más de 7 días.

## Contrato

### `POST /api/auth/password-reset/request` (público)

Request:

```json
{ "email": "usuario@example.com" }
```

Respuestas:

- `202 Accepted`, cuerpo vacío o `{"message":"Si el correo está registrado, recibirás un enlace."}`.
- `400` correo con formato inválido (`ApiError`).
- `429` límite excedido (`ApiError` genérico).

La respuesta `202` es idéntica para correo existente, inexistente, inactivo o sin correo.

### `POST /api/auth/password-reset/confirm` (público)

Request:

```json
{ "token": "token-recibido-por-correo", "password": "NuevaClave2026!" }
```

Respuestas:

- `204 No Content`: contraseña actualizada, token consumido y sesiones revocadas.
- `400` token inválido/vencido/usado o contraseña fuera de política (`ApiError`).
- `429` límite excedido.

### Efectos del cambio de contraseña

- `usuarios.password` = hash BCrypt de la nueva contraseña.
- `usuarios.password_actualizada` = instante del cambio.
- `password_reset_tokens.usado_en` = instante del uso; demás tokens del usuario se marcan usados.
- JWT: el login emite claim `pwd` (epoch de `password_actualizada`); `JwtAuthFilter`
  rechaza tokens con `pwd` anterior al valor actual. Tokens sin claim se rechazan
  (logout único al desplegar esta versión).
- Se envía un correo de confirmación "Tu contraseña cambió" al usuario (sin enlace).

## Envío del correo

- Se reutiliza `EmailSender`/`SendGridEmailSender`; no se pasa por el endpoint autenticado
  del panel (`/api/emails`) ni por su RBAC.
- El envío se despacha de forma asíncrona para que el tiempo de respuesta no dependa de
  la existencia de la cuenta ni de la latencia del proveedor.
- Contenido en texto plano y HTML simple:

```text
Asunto: Restablece tu contraseña de CYD Modulares

Recibimos una solicitud para restablecer tu contraseña.
Abre este enlace dentro de los próximos 30 minutos:
{baseUrl}/restablecer?token={token}

Si no solicitaste este cambio, ignora este mensaje.
```

- Enlace construido con `RESET_LINK_BASE_URL`; nunca con el header `Host` del request.
- Error del proveedor: se registra el fallo sin token; la respuesta al cliente sigue
  siendo `202` para no filtrar información.

## Frontend

### `/recuperar` — Solicitar enlace

- Campo correo (`type="email"`, `autocomplete="email"`, `inputmode="email"`), etiqueta visible.
- Botón "Enviar enlace"; estado de carga y bloqueo durante el request.
- Confirmación genérica accesible (`role="status"`): "Si el correo está registrado,
  recibirás un enlace en unos minutos. Revisa también el correo no deseado."
- Enlace "Volver a iniciar sesión".

### `/restablecer?token=…` — Nueva contraseña

- Sin token o token ausente → estado inválido con enlace a `/recuperar`.
- Campos "Nueva contraseña" y "Confirmar contraseña" con mostrar/ocultar, mínimo 8 y
  máximo 72; error si no coinciden; foco en el primer error al enviar.
- Envío a `confirm`; `204` → estado de éxito con botón "Iniciar sesión".
- `400` → mensaje "El enlace venció o ya fue usado. Solicita uno nuevo." y enlace a `/recuperar`.
- Limpiar el token de la URL con `history.replaceState` tras leerlo.
- Configurar `Referrer-Policy: no-referrer` para la SPA (Cloudflare `_headers`) y no
  registrar la URL con token en analítica.

### Login

- Añadir enlace "¿Olvidaste tu contraseña?" junto al campo de contraseña.
- Mantener el mensaje actual de solicitud de cuenta para usuarios sin acceso.

## Configuración

| Variable | Requerida | Default | Uso |
|---|---:|---|---|
| `RESET_TOKEN_TTL_MINUTES` | No | `30` | Vigencia del enlace |
| `RESET_LINK_BASE_URL` | Sí en prod | `http://localhost:4200` | Base del enlace |
| `RESET_RATE_MAX_POR_IP` | No | `10` | Solicitudes por ventana e IP |
| `RESET_RATE_MAX_POR_CUENTA` | No | `3` | Solicitudes por ventana y cuenta |
| `RESET_RATE_VENTANA_MINUTOS` | No | `15` | Ventana de límite |
| `APP_BOOTSTRAP_ADMIN_EMAIL` | No | — | Correo del administrador inicial |

`JWT_SECRET` y credenciales de correo se mantienen fuera del repositorio.

## Rate limiting y auditoría

- Extender `RateLimitConfig` con las rutas de recuperación y políticas propias
  (por IP en `request` y `confirm`; por cuenta en `request`).
- Auditoría mínima por evento: tipo (`SOLICITADO`, `CONSUMIDO`, `RECHAZADO`), usuario
  (si existe), IP, timestamp y resultado. Nunca token, contraseña ni hash.
- Reutilizar `EmailLog` para el resultado del envío (destinatario, asunto, estado).

## Testing Strategy

- **Unit:** token (longitud 43, hash SHA-256, expiración, un solo uso, invalidación previa),
  servicio (correo desconocido/inactivo no emite ni lanza), política de contraseña.
- **Integración MockMvc:** `202` uniforme para existente/inexistente; `400` token inválido;
  `429` al exceder límite; confirmación actualiza hash y `password_actualizada`.
- **Seguridad:** token usado/vencido rechazado; JWT previo al cambio rechazado; correo
  enviado sin token en logs.
- **Frontend:** validación de formularios, estados de éxito/error, ausencia de token en URL
  tras la carga.
- **E2E local:** solicitud → enlace capturado en proveedor de prueba → nueva contraseña →
  login; sesión anterior recibe `401`.

## Boundaries

- **Always:** respuesta genérica, token hasheado, un solo uso y expiración, revocación de
  JWT, límite de solicitudes, HTTPS en el enlace, auditoría sin secretos.
- **Ask first:** agregar columna `email`, cambiar el contrato JWT, agregar dependencias,
  modificar RBAC, enviar correos reales en pruebas, definir política de cuentas inactivas.
- **Never:** revelar si el correo existe, enviar contraseñas temporales, guardar token en
  claro, reutilizar tokens, exponer tokens en logs/analítica, permitir enlaces sin expiración.

## Estado de implementación (V1)

Implementado el 2026-12-07 con estos recortes acordados:

- Sin claim `pwd` ni revocación de JWT: RB-08 y los criterios de sesiones previas
  quedan diferidos a V2. Un JWT emitido antes del cambio sigue vigente hasta expirar.
- Correo obligatorio en cuentas nuevas; las existentes pueden registrarlo desde el
  panel de usuarios y sin correo no pueden recuperar contraseña.
- Límites: por cuenta 3/15 min (silencioso) y por IP 10/15 min (`429`), configurables.
- El correo de confirmación "Tu contraseña cambió" queda diferido.
- Implementación: `auth/reset/*` (entidad, repositorio, DTOs, servicio y controlador),
  `/recuperar` y `/restablecer` en la SPA, campo correo en usuarios, pruebas
  `PasswordResetControllerTest` y `_headers` con `Referrer-Policy: no-referrer`.

## Success Criteria

- [ ] `POST /api/auth/password-reset/request` responde `202` idéntico exista o no la cuenta.
- [ ] Solo cuentas activas con correo reciben enlace; token hasheado en base de datos.
- [ ] El enlace vence a los 30 minutos y falla al reutilizarse.
- [ ] `POST /api/auth/password-reset/confirm` actualiza la contraseña y revoca sesiones previas.
- [ ] Los JWT emitidos antes del cambio son rechazados con `401`.
- [ ] Solicitudes repetidas se limitan con `429` sin filtrar cuentas.
- [ ] Login incluye acceso a `/recuperar`; pantallas funcionan con teclado y lector de pantalla.
- [ ] Panel de usuarios permite registrar el correo y valida unicidad.
- [ ] La suite `mvn test` y `npm run build` quedan verdes.

## Out of Scope (Deferred)

- Recuperación por SMS o preguntas de seguridad — V2.
- MFA y códigos de un solo uso por app autenticadora — V2.
- Notificación por correo al administrador de cada solicitud — V2.
- Autoservicio de cambio de correo — V2.

## Open Questions

- [ ] ¿El correo será obligatorio para todas las cuentas nuevas? Propuesta: sí, con
  backfill asistido para las existentes.
- [ ] ¿Las cuentas inactivas pueden recuperar contraseña? Propuesta: no; el administrador
  reactiva la cuenta.
- [ ] ¿Se registra ADR para el claim `pwd` y la revocación de JWT? Propuesta: ADR 0016.
- [ ] ¿Se registra ADR para el correo obligatorio en usuarios? Propuesta: ADR 0017.
- [ ] Proveedor de correo para desarrollo local: captura en log o contenedor tipo MailHog.

## Referencias

- OWASP Forgot Password Cheat Sheet — respuestas uniformes, tokens de un solo uso, entropía.
- OWASP ASVS 4.0 — V2.5 (recuperación de credenciales) y V3 (gestión de sesiones).
- NIST SP 800-63B — requisitos de secretos memorizados y límites de intentos.
- CWE-640 (Weak Password Recovery Mechanism), CWE-204 (Observable Response Discrepancy).
- ADR 0002 (despliegue separado), ADR 0003 (RBAC), ADR 0008 (historial de correo sin cuerpo).
