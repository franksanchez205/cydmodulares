# Spec: Platform Shell — V1

**Estado:** Draft para revisión humana  
**Módulo:** `platform-shell`  
**Depende de:** —

## Objective

Construir la base integrada del proyecto CYD Modulares: autenticación, autorización por roles, shell de navegación, configuración, manejo de errores y convenciones comunes para POS, panel de correos y agente IA.

**Usuarios:** Administrador, Especial, Vendedor (según `constitucion.md`), autenticados en una sola plataforma.

**Éxito:** un usuario inicia sesión, navega por módulos permitidos y el backend aplica RBAC, errores homogéneos y configuración segura.

## Tech Stack

- Java 17, Spring Boot 3.2.x, Maven
- Spring Web, Spring Data JPA, Spring Security, JWT (`jjwt 0.11.5`)
- MySQL (InnoDB, utf8mb4)
- Angular (shell SPA)
- JUnit 5, Mockito, MockMvc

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
npm start
```

## Project Structure

```text
backend/                                # Spring Boot API (deploy independiente)
  src/main/java/com/cydmodulares/platform/
    PlatformApplication.java
    shared/security/      # SecurityConfig, JwtService, JwtAuthFilter, UserDetails
    shared/error/         # ApiError, GlobalExceptionHandler
    shared/config/        # CORS por entorno, env config
    auth/                 # login, perfil actual
    users/                # CRUD usuarios admin
frontend/                               # Angular SPA (deploy independiente)
  src/app/
    core/                 # auth, guards, interceptors, layout
    shared/               # componentes UI comunes
    pos/
    email-panel/
    ai-agent/
  src/environments/       # apiBaseUrl por entorno
```

## Code Style

```java
public record LoginRequest(@NotBlank String usuario, @NotBlank String password) {}
public record LoginResponse(String token, String perfil, String usuario) {}

@RestController
@RequestMapping("/api/auth")
class AuthController {
  private final AuthService authService;
  AuthController(AuthService authService) { this.authService = authService; }

  @PostMapping("/login")
  ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
    return ResponseEntity.ok(authService.login(request));
  }
}
```

Convenciones: DTOs Java records, sin entidades JPA en respuestas, `@Transactional` en servicios mutantes, Conventional Commits.

## Testing Strategy

- **Unit:** servicios de auth/usuarios, JWT, RBAC.
- **Integration/MockMvc:** login, 401/403, rutas protegidas.
- **Frontend:** guards/interceptor/auth service.
- Cobertura mínima objetivo: 80% en módulos nuevos críticos.

## Boundaries

- **Always:** validar entrada, usar BCrypt, JWT stateless, `ApiError` homogéneo, secretos por env vars, `mvn test` verde, CORS en lista blanca por entorno.
- **Ask first:** agregar dependencias, cambiar esquema auth, cambiar estrategia de sesiones/tokens, modificar matriz RBAC, agregar orígenes CORS.
- **Never:** exponer `password`, versionar secretos, desactivar seguridad para “probar rápido”, exponer entidades JPA, usar CORS `*` con credenciales.

## Success Criteria

- [x] `POST /api/auth/login` autentica usuario activo y devuelve JWT.
- [x] Cuentas inactivas o credenciales inválidas reciben error apropiado sin filtrar secretos.
- [x] Rutas `/api/**` (excepto login/health público definido) exigen JWT válido.
- [x] RBAC se aplica por rol según matriz de `constitucion.md`.
- [x] Errores REST usan `ApiError` (`timestamp`, `status`, `error`, `message`, `path`).
- [x] Frontend tiene layout shell y guards por rol.

## Out of Scope (Deferred)

- SSO/OAuth externo — V2.
- MFA — V2.
- Multi-tenant — V2.

## RBAC Unificado (ADR 0003)

| Recurso | Administrador | Especial | Vendedor |
|---|---|---|---|
| `POST /api/auth/login` | Público | Público | Público |
| `/api/usuarios/**` | CRUD + activar/desactivar | Denegado | Denegado |
| `/api/categorias/**` | CRUD | Crear/Leer/Editar (sin eliminar) | Solo lectura |
| `/api/productos/**` | CRUD | CRUD | Solo lectura |
| `/api/clientes/**` | CRUD | Denegado | Crear/Leer/Editar (sin eliminar) |
| `/api/ventas/**` | CRUD + factura | Denegado | Crear/Leer + factura |
| `/api/reportes/**` | Completo + exportación | Denegado | Denegado |
| `/api/emails/**` | Enviar + historial + config | Enviar + historial | Denegado |
| `/api/ai/chat/**` | Usar + config/auditoría | Usar | Usar (solo datos permitidos por su RBAC) |

## Open Questions

- [x] Despliegue: frontend y backend separados (ADR 0002, 2026-12-02).
- [x] RBAC extendido para email/IA definido (ADR 0003, 2026-12-02).