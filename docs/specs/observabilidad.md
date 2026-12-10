# Observabilidad

Issues: #8 (épica), #81, #82, #83

## Objetivo

La API casi no deja rastro: el único log es el de los errores 500 en `GlobalExceptionHandler`, en texto plano. En
producción no hay forma de saber si está lenta, si la base de datos es el cuello de botella, si alguien prueba
credenciales o reusa un refresh token robado.

Esta spec cubre la épica completa. Cada sub-issue se implementa en su propio PR, en orden. La sección de #81 está al
detalle; las de #82 y #83 fijan su alcance y se detallan en sus PRs, antes de implementarse.

## Reglas comunes

- **APIs neutrales:** SLF4J, Micrometer Observation y Micrometer Tracing. La API solo habla OTLP; el backend
  (Prometheus, Tempo, Loki, Grafana u otro) se elige fuera de ella.
- **Sin perfil `otel`, ninguna llamada de red de telemetría.** La API sigue escribiendo logs JSON en stdout.
- **Datos sensibles nunca en logs ni en atributos de telemetría:** solo IDs (`user.id`, ID del recurso). Nunca
  emails, nombres, contraseñas, tokens, hashes, montos, descripciones ni nombres de categoría.
- **Logs a stdout**, sin archivos ni rotación en el contenedor: la rotación es de Docker y la centralización de Loki.

## #81 Logs estructurados con eventos de negocio y seguridad

### Alcance

- Logs JSON en formato ECS (`logging.structured.format.console: ecs`) por defecto. El perfil `dev` conserva el texto.
- `trace.id` y `span.id` en cada línea emitida dentro de una petición: Micrometer Tracing con el puente de
  OpenTelemetry, **sin exportador**. Las claves del MDC se renombran con `management.tracing.mdc.trace-id-key` y
  `span-id-key` a los nombres de ECS.
- `user.id` en el MDC durante toda petición autenticada, puesto por `JwtAuthenticationFilter` y retirado al terminar.
- Eventos con la clave `event.action` usando la API fluida de SLF4J (`addKeyValue`), según la tabla de eventos.
- `service.name` sale de `spring.application.name` y `service.version` de la versión del proyecto.
- Limpieza de niveles:
  - `application-dev.yaml`: se quitan `org.hibernate.orm.jdbc.bind: TRACE` (vuelca hashes de contraseña y montos)
    y `org.springframework.security: DEBUG`. Se conserva `org.hibernate.SQL: DEBUG` (no lleva valores).
  - Tests: salida en texto y sin ruido de arranque.

### Fuera de alcance

- Exportar trazas, métricas o logs (#82). Sin exportador, las trazas solo existen para correlacionar los logs.
- Dashboards y alertas (#83).
- Auditoría persistida en base de datos.
- Publicar eventos de dominio para contarlos como métricas: las métricas HTTP y LogQL ya cubren esos conteos.
- IP del cliente en los eventos.
- Eventos de lectura, de errores de validación (`400`) y de recursos no encontrados (`404`).

### Eventos

| `event.action`                 | Nivel                     | Campos extra                         | Cuándo                                                      |
|--------------------------------|---------------------------|--------------------------------------|-------------------------------------------------------------|
| `user.registered`              | INFO                      | `user.id`                            | Alta de usuario confirmada.                                 |
| `user.register.rejected`       | WARN                      | `event.reason: duplicate`            | Registro con un email ya existente, también si es concurrente. |
| `user.login`                   | INFO                      | `user.id`                            | Login correcto.                                             |
| `user.login.failed`            | WARN                      | `user.id` si el email existe         | Email inexistente o contraseña incorrecta.                  |
| `refresh_token.reuse_detected` | WARN                      | `user.id`                            | Se presenta un refresh token ya revocado o rotado; se revocan todas las sesiones del usuario. |
| `refresh_token.rejected`       | WARN                      | `event.reason`: `unknown`, `expired` | Refresh token que no existe o que expiró.                   |
| `user.logout`                  | INFO                      | `user.id`                            | Logout.                                                     |
| `rate_limit.exceeded`          | WARN                      | `rate_limit.policy`: `login`, `signup`, `refresh`, `api` | Respuesta `429`. `user.id` llega por el MDC si la petición está autenticada. |
| `access_token.invalid`         | WARN; DEBUG si expiró     | `event.reason`: `invalid`, `expired`, `wrong_type` | Access token con firma inválida, malformado, expirado o que no es de tipo `access`. |
| `category.created`, `.updated`, `.deleted`    | INFO | `category.id`    | Tras confirmar la operación.                       |
| `transaction.created`, `.updated`, `.deleted` | INFO | `transaction.id` | Tras confirmar la operación.                       |
| `budget.created`, `.updated`, `.deleted`      | INFO | `budget.id`      | Tras confirmar la operación.                       |

En los eventos de negocio, `user.id` llega por el MDC. El mensaje de cada evento es una frase fija sin datos
variables; los datos van solo en los campos.

### Comportamiento y casos borde

- Petición sin autenticar o con token inválido: sus líneas no llevan `user.id`.
- `user.id` no se filtra a otra petición: el MDC se limpia al terminar cada petición, también si lanza una excepción.
- Fuera de una petición (arranque, tareas): las líneas no llevan `trace.id` ni `user.id`.
- Un evento de negocio o de alta solo se registra si la operación se confirmó: un `409` por duplicado concurrente o
  un `404` al borrar un recurso ya borrado no dejan `created` ni `deleted`.
- Un token expirado es lo normal en una sesión inactiva: va en DEBUG para no inundar los WARN.
- `user.login.failed` con un email inexistente no lleva `user.id` ni el email.
- Los logs de los `500` en `GlobalExceptionHandler` pasan a JSON sin cambiar su contenido.
- Los errores de PostgreSQL se registran sin su `Detail` (`logServerErrorDetail=false`): repite valores como el email
  o el nombre de la categoría.
- Boot no crea su usuario por defecto: imprimía una contraseña generada al arrancar.
- Las cabeceras `traceparent` y `b3` del cliente se ignoran (`management.tracing.propagation.consume: []`): si no,
  elegiría su `trace.id`. Si un gateway propio llega a propagar trazas, se vuelve a activar.

### Criterios de aceptación

- [x] Sin perfil activo, cada línea de log es un JSON ECS con `@timestamp`, `log.level`, `service.name` y `message`.
- [x] Con el perfil `dev`, los logs salen en texto.
- [x] Una línea emitida durante una petición incluye `trace.id` y `span.id`.
- [x] Dada una petición autenticada, cuando emite logs, entonces todas sus líneas incluyen su `user.id`.
- [x] Dada una petición autenticada seguida de una anónima en el mismo hilo, la anónima no incluye `user.id`.
- [x] Cuando se reusa un refresh token rotado, entonces queda un WARN `refresh_token.reuse_detected` con el
      `user.id` del dueño.
- [x] Cuando falla un login, entonces queda un WARN `user.login.failed` que no contiene ni el email ni la contraseña.
- [x] Cuando se registra un email duplicado, entonces queda un WARN `user.register.rejected` sin el email.
- [x] Cuando una petición recibe `429`, entonces queda un WARN `rate_limit.exceeded` con su `rate_limit.policy`.
- [x] Cuando llega un access token manipulado, entonces queda un WARN `access_token.invalid`; si solo expiró, no hay
      WARN.
- [x] Crear, editar o borrar una categoría, una transacción o un presupuesto deja un INFO con su ID.
- [x] Ningún evento contiene email, contraseña, token, hash, monto ni descripción.
- [x] Con el perfil `dev`, crear un usuario no vuelca el hash de la contraseña en el log.
- [x] Hay tests de los eventos de seguridad.
- [x] La API no abre ninguna conexión de telemetría.

## #82 Exportar trazas, métricas y logs con OpenTelemetry

Pendiente de detallar en su PR. Alcance acordado:

- Exportación OTLP de trazas, métricas y logs, activada solo con el perfil `otel`, hacia `OTLP_ENDPOINT` (por
  defecto `http://localhost:4318`). Los logs exportados conservan `event.action` y `user.id`.
- Muestreo con `TRACING_SAMPLING_PROBABILITY`: `0.1` por defecto, `1.0` en `dev`.
- Spans y tiempos por consulta JDBC sin los valores de los parámetros; métricas de Hikari, repositorios, HTTP y
  módulos de Spring Modulith.
- Atributos `service.version` y `deployment.environment.name` (`DEPLOYMENT_ENVIRONMENT`).
- Actuator: `management.endpoints.access.default: none` y solo `health` con probes, sin autenticación ni detalles.
- Servicio `lgtm` en el perfil `observability` del compose, publicado solo en `127.0.0.1`.

## #83 Dashboards y alertas de Grafana como código

Pendiente de detallar en su PR. Alcance acordado:

- Dashboards provisionados en `observability/grafana/`: API, base de datos, y seguridad y negocio (por
  `event.action`).
- Alertas: tasa de 5xx, p95, API sin datos, pool de Hikari saturado, cualquier `refresh_token.reuse_detected` y
  picos de `user.login.failed` y `rate_limit.exceeded`.
- Receiver `postgresql` del Collector y contrato de datasources con UIDs fijos `prometheus`, `tempo` y `loki`.

## Contrato

### Endpoints

Sin endpoints nuevos ni cambios en las respuestas.

### Campos de log

| Campo               | Origen                         | Presente en                               |
|---------------------|--------------------------------|-------------------------------------------|
| `trace.id`          | MDC (Micrometer Tracing)       | Líneas emitidas dentro de una petición    |
| `span.id`           | MDC (Micrometer Tracing)       | Líneas emitidas dentro de una petición    |
| `user.id`           | MDC (`JwtAuthenticationFilter`) o del evento | Peticiones autenticadas y eventos de usuario |
| `event.action`      | Evento                         | Eventos de la tabla                       |
| `event.reason`      | Evento                         | Rechazos con varias causas                |
| `rate_limit.policy` | Evento                         | `rate_limit.exceeded`                     |
| `category.id`, `transaction.id`, `budget.id` | Evento | Eventos de negocio                        |
