# Constitución del Proyecto: Sistema POS CYD Modulares (`pos-cyd-springboot`)

Documento rector de arquitectura, estructura, reglas de negocio, seguridad, modelo de datos y gobernanza técnica para el sistema de Punto de Venta (POS) de **CYD Modulares**, implementado exclusivamente con **Java 17 + Spring Boot 3.2.0 + MySQL** (`com.cydmodulares:pos`).

> [!IMPORTANT]
> **Pila única oficial:** Todo el sistema se construye sobre **Java 17, Spring Boot 3.2.0, Maven, Spring Web, Spring Data JPA, Spring Security, JWT (`jjwt 0.11.5`) y MySQL**.

---

## 1. Propósito y Alcance del Sistema

El backend REST en Spring Boot centraliza la operación comercial, control de inventario, facturación y analítica de **CYD Modulares** (mobiliario modular):

- **Autenticación y control de acceso:** Login stateless con JWT y permisos estrictos por perfil (`Administrador`, `Especial`, `Vendedor`).
- **Usuarios:** Administración de cuentas, perfiles, activación/desactivación y registro de último acceso.
- **Catálogo e inventario:** Gestión de categorías y productos, generación secuencial de códigos, control de stock y márgenes de precio.
- **Clientes:** Registro de clientes, historial acumulado de compras y fecha de última compra.
- **Ventas y facturación:** Registro transaccional de ventas, cálculo de neto/impuesto/total, actualización atómica de inventario y generación de factura PDF.
- **Tablero y reportes:** Métricas ejecutivas, ranking de productos, desempeño por vendedor/comprador, filtros por rango de fechas y exportación.

---

## 2. Principios Rectores e Invariantes Arquitectónicos

| Principio | Regla obligatoria |
| :--- | :--- |
| **Monopila Spring Boot** | Todo el código del proyecto reside bajo la estructura estándar Maven (`src/main/java/com/cydmodulares/pos/`, `src/main/resources/`, `src/test/java/`). No se admiten fuentes sueltas en la raíz ni tecnologías externas a la pila declarada en `pom.xml`. |
| **Separación estricta de capas** | Flujo único: `Controller` (HTTP, validación de entrada, DTOs) -> `Service` (reglas de negocio y transacciones `@Transactional`) -> `Repository` (Spring Data JPA) -> `Model` (entidades JPA). Prohibido exponer entidades JPA directamente en respuestas REST. |
| **Seguridad stateless con JWT** | Todas las rutas `/api/**` (excepto `POST /api/auth/login`) exigen un token JWT válido validado en `SecurityFilterChain`. Las contraseñas se cifran exclusivamente con `BCryptPasswordEncoder`. |
| **Autorización en servidor** | Los permisos por rol (`ROLE_ADMINISTRADOR`, `ROLE_ESPECIAL`, `ROLE_VENDEDOR`) se exigen en el backend mediante `@PreAuthorize` y reglas de `HttpSecurity`. |
| **Atomicidad transaccional** | Toda operación que afecte múltiples tablas (como registrar, editar o anular una venta) se ejecuta bajo `@Transactional` para garantizar consistencia entre ventas, stock de productos e historial de clientes. |
| **Cero secretos versionados** | Credenciales de base de datos y secreto JWT se inyectan por variables de entorno (`DB_URL`, `DB_USER`, `DB_PASSWORD`, `JWT_SECRET`) en `application.properties`. |
| **Calidad verificable** | Cada módulo implementado debe contar con pruebas automatizadas en `src/test/java/com/cydmodulares/pos/` que pasen `mvn test`. |

---

## 3. Reglas de Negocio del Dominio (CYD Modulares)

Toda implementación de servicios y controladores debe hacer cumplir las siguientes reglas de negocio:

### 3.1 Usuarios y Acceso
- **Perfiles válidos:** Solo existen tres perfiles: `Administrador`, `Especial` y `Vendedor`.
- **Unicidad de usuario:** El identificador de acceso (`usuario`) es obligatorio y único en el sistema (`409 Conflict` si ya existe).
- **Estado de cuenta:** Solo usuarios con `estado = 1` (activo) pueden autenticarse; cuentas desactivadas (`estado = 0`) deben ser rechazadas al iniciar sesión.
- **Protección de contraseña:** En creación la contraseña es obligatoria; en actualización es opcional (si se omite o llega vacía, se conserva el hash BCrypt existente). Nunca se devuelve el campo `password` en respuestas de la API.
- **Auditoría de acceso:** Cada inicio de sesión exitoso actualiza `ultimo_login` con la fecha y hora actual.

### 3.2 Categorías y Productos
- **Categorías únicas:** El nombre de categoría es obligatorio y no puede duplicarse. No se permite eliminar una categoría que tenga productos asociados (`409 Conflict`).
- **Relación obligatoria:** Todo producto pertenece a una categoría existente (`id_categoria`).
- **Código de producto:** Debe ser único. Si no se proporciona manualmente, se autogenera de forma secuencial por categoría (`<id_categoria>01` para el primer producto, o `máximo + 1`).
- **Integridad numérica:** `stock`, `precio_compra` y `precio_venta` deben ser mayores o iguales a cero (`>= 0`). Cuando se aplique margen porcentual (por defecto `40%`), `precio_venta = precio_compra * (1 + porcentaje / 100)`.
- **Contador de ventas:** Cada producto inicia con `ventas = 0` y se incrementa según las unidades vendidas.

### 3.3 Clientes
- **Datos requeridos:** Nombre, documento de identificación, correo electrónico, teléfono, dirección y fecha de nacimiento son obligatorios.
- **Historial comercial:** Todo cliente inicia con `compras = 0`; cada venta incrementa su contador de compras en la cantidad de unidades adquiridas y actualiza `ultima_compra`.

### 3.4 Ventas, Inventario y Facturación
- **Código secuencial de factura:** Cada venta tiene un `codigo` numérico incremental (comenzando en `10001` si no existen ventas previas).
- **Actores obligatorios:** Toda venta vincula un cliente existente (`id_cliente`) y el usuario vendedor autenticado (`id_vendedor`).
- **Validación de stock:** Prohibido vender productos con `stock == 0` o en una cantidad superior al `stock` disponible.
- **Actualización al vender:** Confirmar una venta descuenta `cantidad` del `stock` del producto, suma `cantidad` a `producto.ventas`, incrementa `cliente.compras` y actualiza `cliente.ultima_compra`. Al editar o anular una venta, se debe revertir primero el impacto previo en stock y compras antes de aplicar el nuevo estado.
- **Cálculo financiero:**
  - `neto`: suma de los subtotales (`precio_unitario * cantidad`) de todos los ítems de la venta.
  - `impuesto`: monto calculado según el porcentaje de impuesto aplicado sobre `neto`.
  - `total`: `neto + impuesto`.
- **Métodos de pago:** Se registra el método de pago utilizado (por ejemplo, `Efectivo`, `TC-<codigo>` o `TD-<codigo>`).
- **Comprobante PDF:** Toda venta registrada permite generar su factura en PDF con los datos fiscales del comercio (CYD Modulares, NIT `901290432-1`, Armenia), cliente, vendedor, detalle de ítems y totales.

### 3.5 Reportes y Tablero
- **Filtrado temporal:** El listado de ventas y los reportes admiten filtrado por rango de fechas (`fechaInicial` y `fechaFinal`).
- **Indicadores ejecutivos:** Totales acumulados de ventas, conteo de categorías, clientes y productos, top de productos más vendidos, ventas agrupadas por vendedor y por comprador, y exportación de reportes.

---

## 4. Matriz de Autorización (RBAC)

| Recurso / Endpoint base | `Administrador` | `Especial` | `Vendedor` |
| :--- | :---: | :---: | :---: |
| `POST /api/auth/login` | Público | Público | Público |
| `/api/usuarios/**` | CRUD completo + activar/desactivar | Denegado | Denegado |
| `/api/categorias/**` | CRUD completo | Crear / Leer / Editar (sin eliminar) | Solo lectura |
| `/api/productos/**` | CRUD completo | CRUD completo | Solo lectura |
| `/api/clientes/**` | CRUD completo | Denegado | Crear / Leer / Editar (sin eliminar) |
| `/api/ventas/**` | CRUD completo + factura | Denegado | Crear / Leer + factura |
| `/api/reportes/**` | Completo + exportación | Denegado | Denegado |

---

## 5. Estructura del Proyecto

```text
ProyectoS3-master (1)/
├── pom.xml                                     # Spring Boot 3.2.0, Java 17, Web, JPA, Security, MySQL, JWT
├── database.sql                                # DDL MySQL (InnoDB, utf8mb4) + datos semilla
├── constitucion.md                             # Documento rector del proyecto
├── src/
│   ├── main/
│   │   ├── java/com/cydmodulares/pos/
│   │   │   ├── PosApplication.java             # Punto de entrada @SpringBootApplication
│   │   │   ├── security/                       # SecurityConfig, JwtService, JwtAuthFilter, CustomUserDetailsService
│   │   │   ├── model/                          # Entidades JPA (Usuario, Categoria, Producto, Cliente, Venta)
│   │   │   ├── repository/                     # Repositorios Spring Data JPA
│   │   │   ├── service/                        # Servicios de negocio (@Transactional)
│   │   │   ├── controller/                     # Controladores REST (/api/**)
│   │   │   ├── dto/                            # DTOs Request/Response (Java records)
│   │   │   └── exception/                      # ApiError, GlobalExceptionHandler y excepciones de dominio
│   │   └── resources/
│   │       └── application.properties          # Datasource MySQL, JPA y configuración JWT por variables de entorno
│   └── test/
│       └── java/com/cydmodulares/pos/          # Pruebas unitarias y MockMvc ejecutadas con `mvn test`
└── target/                                     # Salida de compilación Maven
```

---

## 6. Stack Tecnológico (`pom.xml`)

| Componente | Tecnología / Artefacto | Versión |
| :--- | :--- | :--- |
| **Lenguaje** | Java | `17` |
| **Framework** | `spring-boot-starter-parent` | `3.2.0` |
| **API REST** | `spring-boot-starter-web` | Gestionada por Boot 3.2.0 |
| **Persistencia** | `spring-boot-starter-data-jpa` (Hibernate) | Gestionada por Boot 3.2.0 |
| **Seguridad** | `spring-boot-starter-security` | Gestionada por Boot 3.2.0 |
| **Tokens JWT** | `io.jsonwebtoken:jjwt-{api,impl,jackson}` | `0.11.5` |
| **Base de datos** | `com.mysql:mysql-connector-j` (`proyectos3`) | Gestionada por Boot 3.2.0 |
| **Pruebas** | `spring-boot-starter-test` (JUnit 5, Mockito, MockMvc) | Gestionada por Boot 3.2.0 |

---

## 7. Modelo de Datos (`database.sql`)

La base de datos `proyectos3` (`InnoDB`, `utf8mb4`) consta de cinco tablas base:

| Tabla | Entidad JPA | Clave / Relaciones | Notas de diseño |
| :--- | :--- | :--- | :--- |
| **`usuarios`** | `Usuario` | `id` (PK) | `nombre`, `usuario`, `password` (BCrypt), `perfil`, `foto`, `estado`, `ultimo_login`, `fecha_creacion`. |
| **`categorias`** | `Categoria` | `id` (PK) | `nombre`, `fecha_creacion`. |
| **`productos`** | `Producto` | `id` (PK), `id_categoria` -> `categorias(id)` | `codigo`, `descripcion`, `imagen`, `stock`, `precio_compra` (`BigDecimal`), `precio_venta` (`BigDecimal`), `ventas`, `fecha_creacion`. |
| **`clientes`** | `Cliente` | `id` (PK) | `nombre`, `documento`, `email`, `telefono`, `direccion`, `fecha_nacimiento`, `compras`, `ultima_compra`, `fecha_creacion`. |
| **`ventas`** | `Venta` | `id` (PK), `id_cliente` -> `clientes(id)`, `id_vendedor` -> `usuarios(id)` | `codigo`, `productos` (JSON actual), `impuesto`, `neto`, `total` (`BigDecimal`), `metodo_pago`, `fecha`. |

> [!NOTE]
> **Evolución del esquema de ventas:** Para integridad referencial y consultas analíticas limpias en JPA, el arreglo JSON en `ventas.productos` debe evolucionar hacia una tabla normalizada `detalle_ventas` (`id`, `id_venta`, `id_producto`, `cantidad`, `precio_unitario`, `subtotal`).

---

## 8. Convenciones de API y Gobernanza

- **Respuestas y errores REST:** Códigos HTTP estándar (`200`, `201`, `204`, `400`, `401`, `403`, `404`, `409`) y cuerpo homogéneo `ApiError` (`timestamp`, `status`, `error`, `message`, `path`) vía `@RestControllerAdvice`.
- **Commits:** *Conventional Commits* (`feat:`, `fix:`, `refactor:`, `test:`, `docs:`, `chore:`).
- **Compuerta de calidad:** Todo cambio debe compilar y aprobar `mvn test`.

### Checklist de Implementación

- [x] **Base Spring Boot y Maven:** `PosApplication`, `application.properties`, manejo global de excepciones y pruebas base.
- [x] **Modelo JPA y repositorios base:** `Usuario`, `Categoria`, `Producto`, `Cliente`, `Venta` y sus `JpaRepository`.
- [x] **Seguridad JWT y autenticación:** `SecurityConfig`, `JwtService`, `JwtAuthFilter`, `CustomUserDetailsService`, `AuthService` y `POST /api/auth/login`.
- [x] **Módulo `/api/usuarios`:** `UsuarioService` y `UsuarioController` con RBAC de `Administrador`.
- [ ] **Módulos de catálogo (`/api/categorias`, `/api/productos`):** Completar controladores, lógica de autogeneración de código, margen y pruebas. *(En curso: `CategoriaService` creado).*
- [ ] **Módulos comerciales (`/api/clientes`, `/api/ventas`):** CRUD de clientes, registro/edición transaccional de ventas, validación de stock y generación de factura PDF.
- [ ] **Módulo de analítica (`/api/reportes`):** Agregaciones para tablero, filtrado por fechas y exportación.
