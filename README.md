# Librería Alejandría

Aplicación web para administrar un catálogo de libros, autores y categorías. La solución es una SPA de HTML, CSS y JavaScript nativo servida por Tomcat, con una API Jakarta Servlet y persistencia PostgreSQL mediante JDBC y HikariCP.

## Arquitectura

La aplicación se organiza en capas unidireccionales `Controller → Service → DAO → DB`. Los servlets reciben y devuelven DTOs; las entidades quedan dentro de servicios y persistencia. `AppContextListener` crea el pool, DAOs y servicios por constructor y los publica en el contexto de la aplicación.

```mermaid
graph LR
  UI[SPA HTML CSS JavaScript] -->|fetch JSON| C[Jakarta Servlets]
  C --> S[Servicios]
  S --> D[DAO JDBC]
  D --> DB[(PostgreSQL 17)]
  Compose[Docker Compose] --> UI
  Compose --> DB
  Compose --> Adminer
```

### Modelo de datos

```mermaid
erDiagram
  AUTHORS ||--o{ BOOKS : escribe
  BOOKS ||--o{ BOOK_CATEGORIES : clasifica
  CATEGORIES ||--o{ BOOK_CATEGORIES : agrupa
  AUTHORS {
    int id PK
    varchar name
    varchar nationality
    int birth_year
  }
  BOOKS {
    int id PK
    varchar isbn UK
    varchar title
    numeric price
    int stock
    int author_id FK
  }
  CATEGORIES {
    int id PK
    varchar name UK
    varchar description
  }
  BOOK_CATEGORIES {
    int book_id PK, FK
    int category_id PK, FK
  }
```

El esquema tiene cuatro tablas, claves foráneas, restricciones e índices de búsqueda. Las semillas incluyen autores, seis categorías y libros con ISBN-13 verificados, stock variable y asociaciones N:M. El límite de año de nacimiento conserva el requisito `birth_year <= 2026`.

## Requisitos

- Docker Desktop o Docker Engine con Docker Compose.
- Para compilar y ejecutar tests directamente: Java 21 y Maven 3.9 o posterior.
- Adminer se publica en el puerto configurable del host para desarrollo.

## Configuración y despliegue

Copia `.env.example` como `.env` y revisa sus valores locales de desarrollo. En PowerShell:

```powershell
Copy-Item .env.example .env
docker compose config
docker compose up --build -d
docker compose ps
```

La SPA queda disponible en `http://localhost:8080` (o el valor de `APP_PORT`) y Adminer en `http://localhost:8081` (o `ADMINER_PORT`). PostgreSQL se publica en `POSTGRES_PORT`, solo si se necesita conexión local desde el host; la aplicación se conecta al servicio `db` en la red privada de Compose. La aplicación espera a que el healthcheck de PostgreSQL indique `healthy`.

### Variables de entorno

| Variable | Uso | Valor de desarrollo del ejemplo |
| --- | --- | --- |
| `POSTGRES_DB` | Base que inicializa PostgreSQL | `alejandria` |
| `POSTGRES_USER` | Usuario de la base | `alejandria` |
| `POSTGRES_PASSWORD` | Contraseña local de desarrollo | Valor ficticio del `.env.example` |
| `POSTGRES_PORT` | Puerto publicado de PostgreSQL en el host, opcional | `5432` |
| `APP_PORT` | Puerto HTTP de Tomcat en el host | `8080` |
| `ADMINER_PORT` | Puerto HTTP de Adminer en el host | `8081` |
| `DB_HOST` | Host JDBC dentro de Compose | `db` |
| `DB_PORT` | Puerto interno de PostgreSQL | `5432` |
| `DB_NAME` | Nombre de la base que usa la aplicación | `alejandria` |
| `DB_USER` | Usuario JDBC | Igual a `POSTGRES_USER` |
| `DB_PASSWORD` | Contraseña JDBC | Igual a `POSTGRES_PASSWORD` |
| `DB_POOL_MAX_SIZE` | Máximo de conexiones de HikariCP | `10` |

`.env` está excluido de Git. Los valores incluidos son únicamente para desarrollo local: no los reutilices en un entorno compartido o publicado.

### Persistencia

Los datos se guardan en el volumen nombrado `postgres_data`. Para comprobar que sobreviven al reinicio, no elimines el volumen:

```powershell
docker compose down
docker compose up -d
docker compose ps
```

No uses `docker compose down -v` para esta prueba: `-v` elimina el volumen y los datos.

### Adminer

Entra en la dirección configurada para Adminer y utiliza:

- Sistema: `PostgreSQL`
- Servidor: `db`
- Usuario, contraseña y base: los valores de `POSTGRES_USER`, `POSTGRES_PASSWORD` y `POSTGRES_DB` del `.env` local

## API

Todas las respuestas JSON usan UTF-8. Los errores se devuelven como `ErrorResponseDTO`; los fallos internos se registran en el servidor y no exponen SQL, stack traces ni detalles de conexión.

| Método | Ruta | Resultado |
| --- | --- | --- |
| `GET` | `/api/books?q={texto}&categoryId={id}` | Lista y filtra por título/ISBN o categoría |
| `GET` | `/api/books/{id}` | Consulta un libro |
| `POST` | `/api/books` | Crea un libro (`201` y `Location`) |
| `PUT` | `/api/books/{id}` | Actualiza libro y categorías |
| `PATCH` | `/api/books/{id}/stock` | Ajusta el stock con `{"delta": 1}` o `{"delta": -1}` |
| `DELETE` | `/api/books/{id}` | Elimina un libro (`204`) |
| `GET` | `/api/authors` y `/api/authors/{id}` | Lista o consulta autores |
| `POST` | `/api/authors` | Crea autor (`201` y `Location`) |
| `PUT` | `/api/authors/{id}` | Actualiza autor |
| `DELETE` | `/api/authors/{id}` | Elimina autor si no tiene libros (`204`) |
| `GET` | `/api/categories` y `/api/categories/{id}` | Lista o consulta categorías |
| `POST` | `/api/categories` | Crea categoría (`201` y `Location`) |
| `DELETE` | `/api/categories/{id}` | Elimina categoría (`204`) |

Los estados de error son `400` (validación o JSON malformado), `404` (recurso inexistente), `409` (ISBN/nombre duplicado o conflicto referencial) y `500` (mensaje genérico).

### Ejemplos con curl

```sh
curl -i "http://localhost:8080/api/books?q=1984&categoryId=2"
curl -i "http://localhost:8080/api/authors"
curl -i "http://localhost:8080/api/categories"
```

Crear un libro (el ISBN de ejemplo es válido y no forma parte de las semillas):

```sh
curl -i -X POST "http://localhost:8080/api/books" \
  -H "Content-Type: application/json; charset=UTF-8" \
  -d '{"isbn":"9780131103627","title":"Lenguaje C","price":25.90,"stock":4,"publishedYear":1978,"authorId":1,"categoryIds":[6]}'
```

El mismo ISBN en otro `POST` responde `409`. Ejemplo de validación `400`:

```sh
curl -i -X POST "http://localhost:8080/api/books" \
  -H "Content-Type: application/json" \
  -d '{"isbn":"9780000000000","title":"ISBN incorrecto","price":1,"stock":1,"authorId":1,"categoryIds":[]}'
```

Ejemplos de recurso inexistente y ajuste de stock:

```sh
curl -i "http://localhost:8080/api/books/999999"
curl -i -X PATCH "http://localhost:8080/api/books/1/stock" \
  -H "Content-Type: application/json" -d '{"delta":1}'
```

## Interfaz

La SPA contiene las pestañas **Catálogo**, **Autores** y **Categorías**. El catálogo ofrece búsqueda por título/ISBN, filtro por categoría, recuento de libros, valor de inventario y alerta de stock menor que cinco. Los formularios permiten CRUD, asociación de autores/categorías y ajuste de stock `+1/-1`.

La navegación admite teclado, las ventanas de diálogo manejan foco y `Escape`, y los mensajes se presentan en toasts. Los valores recibidos de la API se insertan con `textContent` y nodos creados con DOM; no se usan frameworks ni manejadores inline.

## Tests

La suite usa JUnit 5 y Mockito, tiene 20 pruebas y no requiere PostgreSQL para ejecutarse. En una estación con Java 21 y Maven:

```sh
mvn clean test
```

También puede ejecutarse Maven dentro de la imagen Java 21 utilizada por el proyecto. En PowerShell, desde la raíz:

```powershell
docker run --rm -v "${PWD}:/workspace" -w /workspace maven:3.9-eclipse-temurin-21-alpine mvn -B test
```

Los tests cubren validaciones y operaciones de servicio, además de commit, rollback y restauración de `autoCommit` en `JdbcBookDAO`. Las verificaciones de navegador y Compose se describen en `AI_WORKFLOW.md`.