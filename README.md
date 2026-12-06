# API Bazar

[![CI](https://github.com/JoanaCA/api-bazar/actions/workflows/ci.yml/badge.svg)](https://github.com/JoanaCA/api-bazar/actions/workflows/ci.yml)

API REST para gestionar el catálogo, los clientes y las ventas de un bazar, con control de stock.
Proyecto basado en el integrador del curso [Desarrollo de APIs con Spring Boot](https://todocodeacademy.com/course/desarrollo-de-apis-con-spring-boot/) de TodoCode Academy, y llevado a un nivel más cercano a un entorno profesional.

> El enunciado original del curso está en [docs/ENUNCIADO.md](docs/ENUNCIADO.md).

## Stack

- Java 21
- Spring Boot 4.2 (Spring Web MVC, Spring Data JPA, Spring Security 7 + JWT, Bean Validation, Actuator)
- MySQL 8.4 y migraciones con Flyway
- OpenAPI 3 / Swagger UI (`springdoc-openapi`)
- MapStruct y Lombok
- JUnit 5, Mockito, AssertJ, Testcontainers y JaCoCo
- Docker, Docker Compose y GitHub Actions
- Maven (wrapper incluido)

## Funcionalidades

- CRUD de **productos**, **clientes** y **ventas**.
- Una venta tiene varios productos con **cantidad** y **precio unitario** (el precio se copia al momento de vender).
- Al registrar una venta se **valida el stock, se descuenta y se calcula el total** en el backend, todo en una transacción.
- Al editar o anular una venta, el stock se **restituye**.
- Listados **paginados y ordenables**.
- Errores en formato estándar **RFC 7807 (`ProblemDetail`)**.
- Reportes: productos con stock bajo, productos de una venta, totales por día y venta de mayor monto.

## Requisitos

- JDK 21 y MySQL 8 (para ejecución local sin contenedores)
- **O bien** Docker y Docker Compose (para levantar API + MySQL con un solo comando, sin instalar JDK ni MySQL)
- Docker en ejecución si vas a correr los tests de integración contra MySQL real con `verify`

## Cómo ejecutarlo con Docker Compose (recomendado)

1. Copiá el archivo de ejemplo y completá tus valores (nunca subas `.env` al repositorio):

   ```bash
   cp .env.example .env
   ```

2. Levantá MySQL 8.4 y la API:

   ```bash
   docker compose up -d --build
   ```

   Compose espera a que MySQL pase su *healthcheck*, ejecuta las migraciones de Flyway, crea el `ADMIN` inicial y expone:
   - API: `http://localhost:8080`
   - Swagger UI: `http://localhost:8080/swagger-ui.html`
   - Healthcheck: `http://localhost:8080/actuator/health`
   - MySQL (opcional desde el host): `localhost:3307` (usuario de app `bazar_app`, base `bazar`)

3. Comandos útiles:

   ```bash
   docker compose ps            # Verifica estado "healthy" de mysql y api
   docker compose logs -f api   # Sigue los logs de la API
   docker compose down          # Detiene contenedores conservando los datos
   docker compose down -v       # Detiene contenedores y borra el volumen de MySQL
   ```

## Configuración

La configuración sensible se toma de variables de entorno:

| Variable | Obligatoria | Valor por defecto | Descripción |
|---|---|---|---|
| `DB_URL` | No | `jdbc:mysql://localhost:3306/bazar?createDatabaseIfNotExist=true` | URL de MySQL |
| `DB_USER` | No | `root` | Usuario de MySQL |
| `DB_PASSWORD` | No | `tu_password` | Contraseña de MySQL |
| `JWT_SECRET` | **Sí** | — | Secreto HS256 (mínimo 32 caracteres). Si falta o es más corto, la app no arranca |
| `ADMIN_USERNAME` | Primer arranque | — | Usuario del `ADMIN` inicial (si aún no hay usuarios en BD) |
| `ADMIN_PASSWORD` | Primer arranque | — | Contraseña del `ADMIN` inicial |
| `CORS_ALLOWED_ORIGINS` | No | *(vacío)* | Lista separada por comas de orígenes CORS permitidos |
| `SWAGGER_ENABLED` | No | `true` | Habilita o deshabilita Swagger UI y `/v3/api-docs` (`false` para ocultar en producción) |
| `MYSQL_ROOT_PASSWORD` | Solo Docker Compose | — | Contraseña de `root` del contenedor MySQL |
| `MYSQL_APP_PASSWORD` | Solo Docker Compose | — | Contraseña del usuario dedicado `bazar_app` en MySQL |
| `MYSQL_HOST_PORT` | No (Docker Compose) | `3307` | Puerto expuesto de MySQL en el host (evita colisiones con `3306`) |

Otras propiedades (`src/main/resources/application.properties`):

| Propiedad | Descripción | Valor |
|---|---|---|
| `bazar.stock.minimo` | Umbral para considerar "stock bajo" | `5` |
| `bazar.security.jwt.expiracion` | Duración del token JWT | `PT1H` (1 hora) |

> No subas contraseñas ni secretos reales al repositorio.

Cómo generar un `JWT_SECRET` seguro:

- PowerShell: `[Convert]::ToBase64String((1..32 | ForEach-Object { Get-Random -Maximum 256 }))`
- Linux / macOS: `openssl rand -base64 32`

## Cómo ejecutarlo en local (sin Docker Compose)

Windows (PowerShell):

```powershell
$env:DB_PASSWORD = "mi_password"
$env:JWT_SECRET = "secreto-aleatorio-de-al-menos-32-caracteres"
# Solo la primera vez, si no hay usuarios en la base:
$env:ADMIN_USERNAME = "admin"
$env:ADMIN_PASSWORD = "MiPasswordAdmin123"
.\mvnw.cmd spring-boot:run
```

Linux / macOS:

```bash
DB_PASSWORD=mi_password \
JWT_SECRET=secreto-aleatorio-de-al-menos-32-caracteres \
ADMIN_USERNAME=admin \
ADMIN_PASSWORD=MiPasswordAdmin123 \
./mvnw spring-boot:run
```

La API queda en `http://localhost:8080`.

## Documentación interactiva (Swagger / OpenAPI) y salud

- **Swagger UI:** `http://localhost:8080/swagger-ui.html` (esquema JSON en `/v3/api-docs`). Podés deshabilitarlos en entornos productivos con `SWAGGER_ENABLED=false`.
- **Cómo probar endpoints protegidos en Swagger:** ejecutá primero `POST /api/v1/auth/login`, copiá el `accessToken`, hacé clic en el botón **Authorize** arriba a la derecha e ingresá el token (sin el prefijo `Bearer`).
- **Actuator Health:** `GET /actuator/health` (y sondas `/actuator/health/liveness` y `/actuator/health/readiness`) responde `{"status":"UP"}` sin detalles internos (`show-details=never`). El resto de endpoints de Actuator permanecen bloqueados.

## Autenticación y roles

La API es **stateless** con tokens **JWT** (`Authorization: Bearer <token>`). Todos los endpoints bajo `/api/v1` exigen autenticación excepto el login.

### Endpoints de autenticación

| Método | Ruta | Quién puede | Respuesta |
|---|---|---|---|
| `POST` | `/api/v1/auth/login` | Público | `200` con `accessToken`, `tokenType` y `expiresIn` / `401` |
| `GET` | `/api/v1/auth/me` | Autenticado | `200` con datos del usuario actual / `401` |
| `POST` | `/api/v1/auth/register` | Solo `ADMIN` | `201` / `403` si es `VENDEDOR` / `409` si ya existe |

### Matriz de permisos (RBAC)

| Recurso | `VENDEDOR` | `ADMIN` |
|---|---|---|
| Productos: `GET` (`/productos`, `/{id}`, `/stock-bajo`) | ✅ | ✅ |
| Productos: `POST` / `PUT` / `DELETE` | ❌ (`403`) | ✅ |
| Clientes: `GET` / `POST` / `PUT` | ✅ | ✅ |
| Clientes: `DELETE` | ❌ (`403`) | ✅ |
| Ventas: `GET` / `POST` / `PUT` (incl. `/{id}/productos`) | ✅ | ✅ |
| Ventas: `DELETE` (anular) y `/reportes/**` (req. 6 y 7) | ❌ (`403`) | ✅ |

## Endpoints

Base: `/api/v1`

### Productos

| Método | Ruta | Descripción | Respuesta |
|---|---|---|---|
| `POST` | `/productos` | Crear producto | `201` + `Location` |
| `GET` | `/productos` | Listar (paginado) | `200` |
| `GET` | `/productos/{id}` | Obtener uno | `200` / `404` |
| `PUT` | `/productos/{id}` | Reemplazar | `200` / `404` |
| `DELETE` | `/productos/{id}` | Eliminar | `204` / `404` / `409` si tiene ventas |
| `GET` | `/productos/stock-bajo` | Productos con stock menor al mínimo (req. 4) | `200` |

### Clientes

| Método | Ruta | Descripción | Respuesta |
|---|---|---|---|
| `POST` | `/clientes` | Crear cliente | `201` / `409` si el DNI ya existe |
| `GET` | `/clientes` | Listar (paginado) | `200` |
| `GET` | `/clientes/{id}` | Obtener uno | `200` / `404` |
| `PUT` | `/clientes/{id}` | Reemplazar | `200` / `404` / `409` |
| `DELETE` | `/clientes/{id}` | Eliminar | `204` / `404` / `409` si tiene ventas |

### Ventas

| Método | Ruta | Descripción | Respuesta |
|---|---|---|---|
| `POST` | `/ventas` | Registrar venta | `201` / `404` / `409` sin stock |
| `GET` | `/ventas` | Listar (paginado) | `200` |
| `GET` | `/ventas/{id}` | Obtener una | `200` / `404` |
| `PUT` | `/ventas/{id}` | Reemplazar (reajusta el stock) | `200` / `404` / `409` |
| `DELETE` | `/ventas/{id}` | Anular (devuelve el stock) | `204` / `404` |
| `GET` | `/ventas/{id}/productos` | Productos de la venta (req. 5) | `200` / `404` |
| `GET` | `/ventas/reportes/dia/{yyyy-MM-dd}` | Monto total y cantidad de ventas del día (req. 6) | `200` |
| `GET` | `/ventas/reportes/mayor` | Venta de mayor monto (req. 7) | `200` / `404` si no hay ventas |

La **paginación** usa los parámetros estándar: `?page=0&size=10&sort=nombre,asc`.

### Ejemplo: registrar una venta

```http
POST /api/v1/ventas
Content-Type: application/json

{
  "clienteId": 1,
  "fechaVenta": "2026-03-07",
  "items": [
    { "productoId": 1, "cantidad": 2 },
    { "productoId": 2, "cantidad": 1 }
  ]
}
```

El total **no se envía**: lo calcula el servidor. `fechaVenta` es opcional (por defecto, hoy).

### Ejemplo de error de validación (`400`)

```json
{
  "title": "Error de validación",
  "status": 400,
  "detail": "La solicitud contiene datos inválidos",
  "errores": {
    "nombre": "El nombre es obligatorio",
    "costo": "El costo no puede ser negativo"
  }
}
```

| Código | Cuándo |
|---|---|
| `400` | Datos inválidos o JSON mal formado |
| `401` | Credenciales inválidas, token ausente, manipulado o expirado |
| `403` | Token válido pero sin permiso para la operación (por ejemplo, `VENDEDOR` en ruta de `ADMIN`) |
| `404` | El recurso (o un producto/cliente referenciado) no existe |
| `409` | Stock insuficiente, DNI o username duplicado, recurso en uso o conflicto de concurrencia |
| `500` | Error inesperado (sin detalles internos) |

## Colección de Bruno

En [`coleccion_bruno/`](coleccion_bruno) hay una colección lista para abrir con [Bruno](https://www.usebruno.com/) con todos los endpoints (carpetas `AUTH`, `CLIENTE`, `PRODUCTO` y `VENTAS`).

1. Ejecutá primero `AUTH/Login` con las credenciales del administrador inicial.
2. Guardá el `accessToken` devuelto en la variable de entorno/colección `token` de Bruno (el resto de las peticiones heredan `Bearer {{token}}`).
3. Creá clientes y productos primero, y después las ventas.

## Pruebas

La suite está dividida en pruebas rápidas (`*Test`, Surefire) y pruebas contra base de datos real (`*IT`, Failsafe):

- **Suite rápida (sin Docker):** ejecuta tests unitarios (dominio, mappers, validaciones de DTOs, services, JWT/seguridad), `GlobalExceptionHandler` y tests de capa web (`@WebMvcTest`, incluyendo matriz RBAC y cobertura de reglas):

  ```bash
  ./mvnw test
  ```

- **Suite completa (requiere Docker en ejecución):** ejecuta todo lo anterior más los tests de repositorios (`@DataJpaTest`), migraciones de Flyway, flujo completo y concurrencia contra **MySQL 8.4 real** mediante Testcontainers, y genera y verifica la cobertura con JaCoCo:

  ```bash
  ./mvnw verify
  ```

  En Windows usá `.\mvnw.cmd test` o `.\mvnw.cmd verify`.

- **Cobertura (JaCoCo):** tras `./mvnw verify` se genera el informe HTML en `target/site/jacoco/index.html`. El build falla si la cobertura cae por debajo de **80% de líneas** o **70% de ramas** sobre el código con lógica.

## Decisiones de diseño

- **Capas**: `controller` → `service` → `repository`. Los controllers no conocen las entidades JPA: reciben y devuelven DTOs (`record`) mapeados con MapStruct.
- **Venta con `DetalleVenta`** en lugar de una relación muchos-a-muchos simple: permite cantidades y conservar el precio histórico.
- **Dinero** en `BigDecimal` y **stock** en `Integer`.
- **Migraciones**: el esquema está versionado con **Flyway** (`V1__esquema_inicial.sql` y `V2__seguridad_usuarios.sql`) y `spring.jpa.hibernate.ddl-auto=validate` comprueba al arrancar que las entidades coincidan con la base.
- **Seguridad**: **Spring Security 7** stateless con **JWT HS256** (OAuth2 Resource Server / Nimbus), contraseñas hasheadas con **BCrypt**, RBAC centralizado en `SecurityFilterChain` (denegar por defecto) y primer `ADMIN` creado vía variables de entorno sin secretos en el repositorio.
- **Concurrencia**: `Producto` usa `@Version` (bloqueo optimista) y `VentaService` actualiza los productos en orden por ID antes de insertar detalles para evitar deadlocks en InnoDB; las colisiones responden `409 Conflict`.
- **Transacciones**: lecturas en `readOnly`; escrituras atómicas.
- **Errores**: un único `@RestControllerAdvice` que responde en formato `ProblemDetail`.

## Hoja de ruta

- [x] Tests unitarios e integración (JUnit 5, Mockito, Testcontainers) y cobertura con JaCoCo
- [x] Migraciones de base de datos con Flyway
- [x] Autenticación y roles con Spring Security + JWT
- [x] Docker, Docker Compose y GitHub Actions
- [x] Documentación OpenAPI / Swagger
