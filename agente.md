# agente.md — Sistema de envío de email

Instrucciones técnicas y de arquitectura para el desarrollo, empaquetado y despliegue de la aplicación.

---

## 1. Objetivo

Aplicación web integral donde el usuario completa un formulario reactivo y envía un correo electrónico. El flujo atraviesa desde la interfaz en **Angular**, pasa por la API REST en **Spring Boot**, se comunica con **SendGrid** para el despacho del correo y registra la auditoría del mensaje en base de datos.

---

## 2. Stack Tecnológico

| Capa | Tecnología | Detalle |
|---|---|---|
| **Frontend** | Angular 20 | Componentes Standalone, Reactive Forms, `HttpClient` |
| **Backend** | Spring Boot 3.3.5 (Java 17) | Spring MVC, Spring Data JPA, Hibernate, Maven 3.9 |
| **Email Service** | SendGrid API v3 | Librería `sendgrid-java` (v4.10.2) |
| **Base de Datos** | H2 Database / MySQL | H2 en memoria para desarrollo/Render free; compatible con MySQL |
| **Empaquetado** | Docker | Build multi-stage (Node 20 + Maven 3.9 + JRE 17) en un solo contenedor |
| **Registro Docker** | Docker Hub | `juliethc/enviocorreo:latest` |
| **Hosting Cloud** | Render | Web Service (runtime Docker) |

---

## 3. Arquitectura del Sistema

```
[ Navegador del Usuario ]
           │
           │ (GET / -> index.html, static assets)
           ▼
┌─────────────────────────────────────────────────────────────┐
│ Contenedor Docker (Render - Puerto 8080)                    │
│                                                             │
│  ┌───────────────────────┐                                  │
│  │ Angular (SPA Estática)│                                  │
│  │ en classpath:/static/ │                                  │
│  └──────────┬────────────┘                                  │
│             │ (POST /api/emails - ruta relativa)            │
│             ▼                                               │
│  ┌───────────────────────────────────────────────────────┐  │
│  │ Spring Boot (API REST)                                │  │
│  │  - EmailController                                    │  │
│  │  - PersistingEmailService ──► H2 DB (email_logs)      │  │
│  │  - SendGridEmailService                               │  │
│  └──────────┬────────────────────────────────────────────┘  │
└─────────────┼───────────────────────────────────────────────┘
              │ (HTTPS POST https://api.sendgrid.com/v3/mail/send)
              ▼
    [ SendGrid Mail Service ] ────► [ Destinatario Final ]
```

### Principios Clave de la Arquitectura:
1. **Un solo artefacto ejecutable**: Angular se compila y sus archivos estáticos se incrustan en `src/main/resources/static/` dentro del archivo JAR de Spring Boot.
2. **Cero CORS en Producción**: Al servirse Angular y Spring Boot desde el mismo host y puerto en Render, el frontend consume `/api/emails` mediante rutas relativas (`apiUrl: '/api'`).
3. **CORS exclusivo para Desarrollo**: Para desarrollo local (`ng serve` en puerto 4200 y Spring Boot en puerto 8080), se dispone de `WebConfig.java` permitiendo el origen `http://localhost:4200`.
4. **Liberación de la ruta raíz (`/`)**: No debe existir ningún `@GetMapping("/")` en controllers de Spring MVC para permitir que `WelcomePageHandlerMapping` entregue el `index.html` de Angular. Los endpoints de diagnóstico se exponen en `/api/status` y `/api/emails/health`.

---

## 4. Estructura del Repositorio

```
ServelessEnvioCorreo/
├── .vscode/
│   └── launch.json                # Variables de entorno locales para VS Code (en .gitignore)
├── frontend/                      # Aplicación Angular 20
│   ├── src/
│   │   ├── app/
│   │   │   ├── components/email-form/  # Formulario reactivo y manejo de estados UI
│   │   │   ├── services/email.service.ts # Cliente HTTP
│   │   │   └── models/                 # Modelos Request/Response
│   │   └── environments/
│   │       ├── environment.ts          # apiUrl: '/api' (producción)
│   │       └── environment.development.ts # apiUrl: 'http://localhost:8080/api'
│   └── angular.json               # outputPath: "dist/frontend"
├── backend/                       # API Spring Boot
│   ├── src/main/java/com/serveless/envio/
│   │   ├── config/
│   │   │   ├── SendGridConfig.java
│   │   │   └── WebConfig.java     # Configuración CORS para dev
│   │   ├── controller/
│   │   │   ├── EmailController.java # POST /api/emails, GET /api/emails/health
│   │   │   └── RootController.java  # GET /api/status
│   │   ├── service/
│   │   │   ├── PersistingEmailService.java # Decorador de persistencia
│   │   │   └── SendGridEmailService.java   # Cliente SendGrid
│   │   ├── repository/EmailLogRepository.java
│   │   ├── model/EmailLog.java
│   │   └── exception/GlobalExceptionHandler.java # Mapeo de errores HTTP 400, 502, 500
│   ├── src/main/resources/
│   │   └── application.yml        # Configuración server, H2 y SendGrid
│   └── pom.xml
├── Dockerfile                     # Multi-stage build optimizado
├── render.yaml                    # Especificación de infraestructura para Render
└── agente.md                      # Documentación del sistema
```

---

## 5. Contrato de la API

### **POST `/api/emails`**
Envía un correo electrónico a través de SendGrid.

**Request Body:**
```json
{
  "to": "destinatario@example.com",
  "toName": "Nombre Destinatario",
  "subject": "Asunto del Correo",
  "message": "<p>Contenido en HTML o texto plano</p>"
}
```

**Respuestas:**
* **`200 OK`**: Correo aceptado y encolado por SendGrid.
  ```json
  { "success": true, "message": "Email sent successfully" }
  ```
* **`400 Bad Request`**: Error de validación (campos requeridos, formato de email, longitud máxima).
* **`502 Bad Gateway`**: SendGrid rechazó la solicitud (credenciales inválidas, remitente no verificado, problemas de conectividad con la API externa).
* **`500 Internal Server Error`**: Falla inesperada o error al persistir en la base de datos.

### **GET `/api/emails/health`**
Endpoint de sondeo de salud (*health check*) utilizado por Render.
* Respuesta: `{"status": "ok"}` (`200 OK`).

### **GET `/api/status`**
Endpoint de metadatos del servicio.
* Respuesta: `{"status": "ok", "service": "envio-correo"}` (`200 OK`).

---

## 6. Variables de Entorno

| Variable | Requerido | Descripción | Ejemplo |
|---|---|---|---|
| `SENDGRID_API_KEY` | **Sí** | API Key con permiso **Mail Send** generada en SendGrid. | `SG.v47JKm...PbL2c` |
| `SENDGRID_FROM` | **Sí** | Remitente verificado en SendGrid (*Single Sender* o dominio). | `fsanchezr2001@gmail.com` |
| `SENDGRID_FROM_NAME` | No | Nombre visible que acompaña al remitente. | `Serveless Envio Correo` |
| `PORT` | No | Puerto HTTP del servidor (inyectado por Render automáticamente). | `8080` |
| `DB_URL` | No | URL de conexión JDBC. Por defecto H2 en memoria. | `jdbc:h2:mem:emaildb;DB_CLOSE_DELAY=-1` |

> ⚠️ **Gotchas Críticos y Lecciones de SendGrid:**
> 1. **Texto pegado accidentalmente (`Copied!`)**: Al copiar la clave desde el portal web de SendGrid, el botón de la interfaz puede incluir el texto del tooltip en el portapapeles (`...PbL2cCopied!`). Esto invalida el hash de la clave y causa error `401 Unauthorized` de SendGrid, que el backend traduce en un `502 Bad Gateway`.
> 2. **Remitente No Verificado**: SendGrid exige verificar el correo del remitente en *Settings → Sender Authentication → Single Sender Verification*. Si el remitente en `SENDGRID_FROM` no coincide exactamente con el remitente validado, SendGrid devuelve error 400/403.

---

## 7. Construcción y Empaquetado Docker

El archivo `Dockerfile` utiliza una estrategia de compilación multi-etapa (*multi-stage build*):

```dockerfile
# 1) Build del frontend Angular
FROM node:20 AS front
WORKDIR /f
COPY frontend/package*.json ./
RUN npm ci
COPY frontend/ .
RUN npm run build

# 2) Build del backend Spring Boot incorporando los estáticos de Angular
FROM maven:3.9-eclipse-temurin-17 AS back
WORKDIR /b
COPY backend/pom.xml .
COPY backend/src ./src
# Copiar el build compilado de Angular directamente a static/ de Spring Boot
COPY --from=front /f/dist/frontend/browser/ ./src/main/resources/static/
RUN mvn -q package -DskipTests

# 3) Imagen final de ejecución: JRE ligero
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=back /b/target/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
```

### Comandos de Construcción y Publicación:
```bash
# Construir la imagen
docker build -t juliethc/enviocorreo:latest .

# Publicar en Docker Hub
docker push juliethc/enviocorreo:latest

# Ejecutar localmente con variables
docker run -p 8080:8080 \
  -e SENDGRID_API_KEY="SG.tu_clave_real" \
  -e SENDGRID_FROM="fsanchezr2001@gmail.com" \
  f2001s/enviocorreo:latest
```

---

## 8. Despliegue en Render

La aplicación se despliega como un **Web Service** en Render usando la imagen Docker:

1. **Creación del Servicio**:
   * En Render Dashboard: **New → Web Service**.
   * Seleccionar **Existing Image** e ingresar `f2001s/enviocorreo:latest` (o conectar el repositorio Git con runtime Docker).
2. **Configuración de Variables de Entorno (Environment)**:
   * Ir a la pestaña **Environment** en Render y agregar:
     * `SENDGRID_API_KEY`: Clave limpia sin sufijos extra.
     * `SENDGRID_FROM`: `fsanchezr2001@gmail.com`.
     * `SENDGRID_FROM_NAME`: `Serveless Envio Correo`.
   * Hacer clic en **Save Changes** (Render reinicia el contenedor con las variables activas).
3. **Health Check**:
   * Configurar `/api/emails/health` en el campo *Health Check Path*.
4. **Verificación de Logs**:
   * En la pestaña **Logs**, verificar que no aparezcan alertas de `SENDGRID_API_KEY is not configured` al iniciar.

---

## 9. Checklist de Implementación y Estado

- [ ] Estructura desacoplada `frontend/` y `backend/`
- [ ] Configuración de CORS en desarrollo (`WebConfig.java`)
- [ ] Formulario reactivo Angular con validaciones y feedback de estados
- [ ] Adaptación de rutas relativas `/api` para producción
- [ ] Decorador de persistencia en BD (`PersistingEmailService` con H2)
- [ ] Integración con SendGrid API v3 (`sendgrid-java`)
- [ ] Verificación de Single Sender en SendGrid (`fsanchezr2001@gmail.com`)
- [ ] Liberación de la ruta raíz Spring MVC (`/api/status`) para permitir la entrega del SPA
- [ ] Dockerfile multi-stage integrando el bundle de Angular en `static/`
- [ ] Compilación y subida exitosa de la imagen a Docker Hub (`f2001s/enviocorreo:latest`)
- [ ] Configuración de Blueprint `render.yaml` y Health Check
- [ ] Despliegue en Render Web Service
