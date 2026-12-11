# Observabilidad

Issues: #8 (épica), #81, #82, #83

## Objetivo

La API casi no deja rastro: el único log es el de los errores 500 en `GlobalExceptionHandler`, en texto plano. En
producción no hay forma de saber si está lenta, si la base de datos es el cuello de botella, si alguien prueba
credenciales o reusa un refresh token robado.

Esta spec cubre la épica completa. Cada sub-issue se implementa en su propio PR, en orden. Las secciones de #81 y #82
están al detalle; la de #83 fija su alcance y se detalla en su PR, antes de implementarse.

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

### Alcance

- Perfil `otel` (`application-otel.yaml`) que activa la exportación OTLP por HTTP hacia `OTLP_ENDPOINT` (por defecto
  `http://localhost:4318`), con `/v1/traces`, `/v1/metrics` y `/v1/logs`. Se combina con cualquier otro perfil
  (`dev,otel`, `otel`).
- Dependencias: `spring-boot-starter-opentelemetry` (sustituye a `spring-boot-micrometer-tracing-opentelemetry` y al
  puente sueltos), `opentelemetry-logback-appender-1.0` y `datasource-micrometer-spring-boot`.
- Fuera de `otel`: `management.otlp.metrics.export.enabled: false` y sin endpoints de trazas ni de logs. Si no se
  apaga, el registry OTLP exporta a `localhost` por defecto.
- **Trazas:** muestreo `parent-based-trace-id-ratio` con `TRACING_SAMPLING_PROBABILITY` (`0.1` por defecto, `1.0` en
  `dev`). Se mantiene `propagation.consume: []`: el padre nunca viene del cliente y manda la proporción.
- **Logs:** un bean `@Profile("otel")` crea el `OpenTelemetryAppender` y lo añade al logger raíz, con todos los pares
  clave-valor (`event.action`, `event.reason`, `rate_limit.policy` y los IDs) y, del MDC, solo `user.id`. Sin
  `logback-spring.xml`: habría que repetir la elección entre ECS y texto que Boot ya hace. A cambio, lo registrado antes
  de crear el bean solo sale por stdout. El trace y el span salen del contexto de OpenTelemetry, no del MDC.
- **JDBC:** un span y un timer por consulta (`jdbc.includes: QUERY`), con el SQL parametrizado y
  `jdbc.datasource-proxy.include-parameter-values: false` explícito.
- **Métricas:** las de Boot, sin código propio: HTTP (`http.server.requests`), Hikari, repositorios de Spring Data
  (`spring.data.repository.invocations`), JVM y módulos de Spring Modulith (`spring-modulith-observability`, ya
  presente).
- **Recurso:** `service.name` (de `spring.application.name`), `service.version` (de `spring.application.version`) y
  `deployment.environment.name` con `DEPLOYMENT_ENVIRONMENT` (por defecto `local`), vía
  `management.opentelemetry.resource-attributes`. Aplica a trazas, logs y métricas.
- **Actuator:** se mantiene `management.endpoints.access.default: none`; solo `health`, con `access: read-only`,
  expuesto por web, `probes.enabled: true`, `show-details: never` y `show-components: never`. `SecurityConfig` deja
  `/actuator/health/**` sin autenticación (el rate limit ya lo excluye).
- `/actuator/health` no tiene rate limit: su respuesta se cachea 5 s (`cache.time-to-live`) para no consultar la base de
  datos en cada petición.
- Las peticiones a `/actuator/**` no generan observaciones HTTP (un `ObservationPredicate`): las probes inundarían
  Tempo y `http.server.requests`.
- `docker-compose.yml`: servicio `lgtm` (`grafana/otel-lgtm` con tag fijo) en el perfil `observability`, con Grafana
  (3000) y OTLP HTTP (4318) publicados solo en `127.0.0.1`. El servicio `api` recibe `OTLP_ENDPOINT: http://lgtm:4318`.
- Los spans de Spring Security se desactivan: no aportan y las probes los generarían.
- Los mensajes de `CategoryAlreadyExistsException` y `MonthlyBudgetAlreadyExistsException` no llevan el nombre de la
  categoría, porque Modulith registra la excepción en el span. La respuesta `409` no cambia.
- `.env.example`, `AGENTS.md` (variables) y el README documentan las variables nuevas y cómo levantar `lgtm`.

### Fuera de alcance

- Tail sampling para conservar todas las trazas de error: se valora en #83, con la config propia del Collector.
- Dashboards, alertas y el receiver `postgresql` (#83).
- Autenticación hacia el Collector: si hace falta, `OTEL_EXPORTER_OTLP_HEADERS`, que Boot ya mapea, sin código.
- OTLP por gRPC.
- Spans manuales en los servicios de dominio: bastan los de HTTP, JDBC y Modulith.

### Comportamiento y casos borde

- Sin `otel` no hay `SpanExporter` ni `LogRecordExporter`, y el `OtlpMeterRegistry` no exporta: cero conexiones.
- El muestreo es head-based: se decide al iniciar la petición, antes de saber si falla. Con `0.1`, ~90 % de los `500`
  no tienen traza en Tempo. El error sigue completo en las métricas (`status=500`) y en los logs, que se exportan
  siempre, sin muestreo y con su `trace.id`; el enlace del log a la traza puede no encontrar nada.
- Con `dev,otel` la consola sale en texto y los logs exportados llevan los mismos atributos que con ECS.
- Si el Collector no responde, la API sigue funcionando: los exportadores van en lotes y descartan lo que no pueden
  enviar, avisándolo en el log. stdout no pierde nada.
- Los atributos exportados siguen la regla común: solo IDs. El SQL de los spans va parametrizado: Hibernate siempre
  usa parámetros enlazados.
- `/actuator/health` responde el estado y los nombres de los grupos (`liveness`, `readiness`), sin componentes ni
  detalles; el resto de `/actuator/**` sigue respondiendo `401` o `404`.
- Las cabeceras `traceparent` y `b3` del cliente se siguen ignorando: el cliente no fuerza el muestreo.

### Criterios de aceptación

- [x] Sin el perfil `otel`, la API no crea exportadores OTLP de trazas, métricas ni logs.
- [x] Con `otel`, las trazas, las métricas y los logs llegan a `OTLP_ENDPOINT`.
- [x] Un log exportado de un evento conserva `event.action` y `user.id` como atributos, también con `dev,otel`.
- [x] El muestreo es `1.0` con `dev` y `0.1` sin variable; `TRACING_SAMPLING_PROBABILITY` lo cambia.
- [x] Una petición que consulta la base de datos genera un span JDBC hijo del HTTP, sin valores de parámetros.
- [x] Se exportan métricas de Hikari, repositorios, HTTP y módulos de Modulith.
- [x] Las trazas, las métricas y los logs llevan `service.name`, `service.version` y `deployment.environment.name`.
- [x] `/actuator/health`, `/actuator/health/liveness` y `/actuator/health/readiness` responden sin autenticación y
      sin detalles; ningún otro endpoint de Actuator es accesible.
- [x] Las probes de health no generan trazas ni entran en `http.server.requests`.
- [x] Los criterios de #81 se siguen cumpliendo (ECS por defecto, texto en `dev`).
- [x] `docker compose --profile observability up -d` levanta `lgtm` publicado solo en `127.0.0.1`.

## #83 Dashboards y alertas de Grafana como código

Pendiente de detallar en su PR. Alcance acordado:

- Dashboards provisionados en `observability/grafana/`: API, base de datos, y seguridad y negocio (por
  `event.action`).
- Alertas: tasa de 5xx, p95, API sin datos, pool de Hikari saturado, cualquier `refresh_token.reuse_detected` y
  picos de `user.login.failed` y `rate_limit.exceeded`.
- Receiver `postgresql` del Collector y contrato de datasources con UIDs fijos `prometheus`, `tempo` y `loki`.

## Contrato

### Endpoints

Sin cambios en las respuestas de la API. Desde #82, públicos y sin componentes ni detalles:

- `GET /actuator/health`
- `GET /actuator/health/liveness`
- `GET /actuator/health/readiness`

### Variables de entorno

Todas opcionales, desde #82:

| Variable                       | Por defecto             | Uso                                          |
|--------------------------------|-------------------------|----------------------------------------------|
| `OTLP_ENDPOINT`                | `http://localhost:4318` | Destino OTLP por HTTP; solo con perfil `otel` |
| `TRACING_SAMPLING_PROBABILITY` | `0.1` (`1.0` en `dev`)  | Proporción de trazas muestreadas             |
| `DEPLOYMENT_ENVIRONMENT`       | `local`                 | Atributo `deployment.environment.name`       |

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
