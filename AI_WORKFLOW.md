# Registro de ingeniería asistida

Este documento conserva decisiones y verificaciones que ocurrieron durante la construcción de **Librería Alejandría**. Añade nuevas entradas al final; no registres conversaciones, incidencias ni resultados que no hayan sucedido.

## Plantilla para nuevas sesiones

### Historial de prompts con Junie
- **Fecha:** AAAA-MM-DD
- **Solicitud:** resumen breve de la petición del usuario.
- **Resultado:** archivos/decisiones que se derivaron.
- **Verificación:** comandos y resultados observados; indica expresamente cualquier bloqueo.

### Decisiones arquitectónicas
- **Decisión:** tecnología o límite adoptado.
- **Motivo:** requisito o evidencia que lo sustenta.
- **Consecuencia:** impacto que deberá tenerse en cuenta.

### Incidencias y resolución
- **Incidencia observada:** síntoma reproducible, sin atribuir una causa no confirmada.
- **Resolución:** cambio realizado.
- **Comprobación:** evidencia posterior al cambio.

## Decisiones arquitectónicas registradas

### Tomcat 10.1 y Servlet 6.0
Se eligió Tomcat 10.1 porque el contrato requiere Jakarta EE 10, Servlet 6.0 y un artefacto WAR. Los controladores son servlets y el composition root es `AppContextListener`; no se añadieron JSP ni frameworks web.

### PostgreSQL 17
PostgreSQL cumple el modelo relacional solicitado y permite restricciones, índices, claves foráneas y transacciones para las relaciones N:M. Compose incluye un volumen nombrado para conservar los datos.

### JDBC puro y HikariCP
Se usa JDBC con sentencias parametrizadas, try-with-resources y transacción explícita en la persistencia libro-categorías. HikariCP gestiona el pool, configurado a partir de variables de entorno. No se incorporó ORM.

### Frontend nativo
HTML semántico, CSS responsivo y JavaScript con `fetch` evitan dependencias frontend adicionales. El contenido remoto se inserta con `textContent` y `createElement`.

## Historial e incidencias reales de esta implementación

### Construcción greenfield y elección de carpeta
- **Solicitud:** implementar la aplicación completa conforme al diseño acordado.
- **Contexto observado:** el directorio inicial era `C:\Windows\System32` y no contenía el proyecto; la ruta previamente indicada `/downloads/BibliotecaAlejandria` tampoco estaba disponible.
- **Decisión:** tras confirmación del usuario, el proyecto se creó en `C:\work\BibliotecaAlejandria`, fuera del directorio protegido de Windows.
- **Verificación:** Compose validó la configuración y PostgreSQL se inició con el esquema y datos semilla.

### Ejecución Java 21 en el entorno
- **Observación:** el entorno tenía Java 25, no tenía Maven local, y sí disponía de Docker Compose y Chrome.
- **Decisión:** los comandos Maven se ejecutaron con la imagen oficial `maven:3.9-eclipse-temurin-21-alpine`, conforme al Java requerido.
- **Verificación:** el WAR compiló y los tests se ejecutaron desde el contenedor Maven/Java 21.

### Desbordamiento de la vista móvil
- **Síntoma:** el documento excedía el viewport de 390 px aunque el contenido visible no parecía justificarlo.
- **Resolución:** se fijaron los elementos `.visually-hidden` al origen del viewport, con recorte, para que las etiquetas accesibles no ampliaran el documento.
- **Comprobación:** Chrome reportó `innerWidth=390`, `documentElement.scrollWidth=390` y `body.scrollWidth=390`.

### Automatización del navegador
- **Síntoma:** una secuencia extensa de pruebas de formularios excedió el tiempo de ejecución antes de devolver resultados.
- **Resolución:** se separaron las operaciones en pruebas de navegador más cortas y se contrastó el estado por API antes de continuar.
- **Comprobación:** alta, edición y baja de libros y autores, alta y baja de categorías, filtros, foco/Escape y renderizado móvil se verificaron; la consola registró cero errores en la carga comprobada.

## Evidencias finales

- `mvn clean test` ejecutado en Maven/Java 21: 20 pruebas, 0 fallos, 0 errores y 0 omitidas. El test de error interno registra la excepción en el log del servidor al comprobar que su detalle no aparece en la respuesta; Mockito informa de su auto-adjunción dinámica del agente.
- `docker compose config` validó la configuración; `docker compose up --build -d` construyó el WAR y dejó `db` en `healthy`, con `app` y `adminer` disponibles. La página de la app y Adminer respondieron `200`.
- Después de `docker compose down` (sin `-v`) y `docker compose up -d`, la API devolvió `200` y mantuvo 10 libros, 9 autores y 6 categorías.
- El smoke test final obtuvo `POST 201` con `Location`, ISBN duplicado `409`, `PATCH` válido `200`, underflow `400`, recurso inexistente `404` y borrado `204`; el registro temporal se eliminó.
- Revisión manual: configuración JDBC leída de variables de entorno, credenciales locales excluidas de Git y del contexto Docker, consultas con parámetros y frontend sin `innerHTML` ni handlers inline. La búsqueda automatizada con `grep` no se pudo ejecutar: la herramienta de búsqueda está limitada a `C:\Windows\System32` y el proyecto fue creado, con autorización, en `C:\work\BibliotecaAlejandria`; el árbol se inspeccionó manualmente.
- La interfaz se comprobó en Chrome con CRUD, filtros, teclado/foco/Escape, contenido de texto seguro y viewport móvil de 390 px, sin errores de consola observados durante esas pruebas.