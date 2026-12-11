# Observabilidad

Issues: #8 (épica), #81, #82, #83

## Objetivo

La API casi no deja rastro: el único log es el de los errores 500 en `GlobalExceptionHandler`, en texto plano. En
producción no hay forma de saber si está lenta, si la base de datos es el cuello de botella, si alguien prueba
credenciales o reusa un refresh token robado.

Esta spec cubre la épica completa. Cada sub-issue se implementa en su propio PR, en orden. Cuando uno cambia algo de
uno anterior, la sección anterior lo indica con "desde #N".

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
- **Trazas:** muestreo `parent-based-trace-id-ratio` con `TRACING_SAMPLING_PROBABILITY` (`1.0` por defecto desde #83: el
  muestreo lo hace el Collector con tail sampling, que todo entorno con el perfil `otel` debe tener). Se mantiene
  `propagation.consume: []`: el padre nunca viene del cliente y manda la proporción.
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

- Tail sampling para conservar todas las trazas de error: llega en #83, con la config propia del Collector.
- Dashboards, alertas y el receiver `postgresql` (#83).
- Autenticación hacia el Collector: si hace falta, `OTEL_EXPORTER_OTLP_HEADERS`, que Boot ya mapea, sin código.
- OTLP por gRPC.
- Spans manuales en los servicios de dominio: bastan los de HTTP, JDBC y Modulith.

### Comportamiento y casos borde

- Sin `otel` no hay `SpanExporter` ni `LogRecordExporter`, y el `OtlpMeterRegistry` no exporta: cero conexiones.
- El muestreo es head-based: se decide al iniciar la petición, antes de saber si falla. Con `0.1`, ~90 % de los `500`
  no tienen traza en Tempo. El error sigue completo en las métricas (`status=500`) y en los logs, que se exportan
  siempre, sin muestreo y con su `trace.id`; el enlace del log a la traza puede no encontrar nada. Desde #83, el tail
  sampling del Collector conserva todas las trazas con error.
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
- [x] El muestreo es `1.0` con `dev` y `0.1` sin variable; `TRACING_SAMPLING_PROBABILITY` lo cambia. Desde #83,
      `1.0` también sin variable.
- [x] Una petición que consulta la base de datos genera un span JDBC hijo del HTTP, sin valores de parámetros.
- [x] Se exportan métricas de Hikari, repositorios, HTTP y módulos de Modulith.
- [x] Las trazas, las métricas y los logs llevan `service.name`, `service.version` y `deployment.environment.name`.
- [x] `/actuator/health`, `/actuator/health/liveness` y `/actuator/health/readiness` responden sin autenticación y
      sin detalles; ningún otro endpoint de Actuator es accesible.
- [x] Las probes de health no generan trazas ni entran en `http.server.requests`.
- [x] Los criterios de #81 se siguen cumpliendo (ECS por defecto, texto en `dev`).
- [x] `docker compose --profile observability up -d` levanta `lgtm` publicado solo en `127.0.0.1`.

## #83 Dashboards, alertas y tail sampling como código

### Alcance

- Todo vive en `observability/`, junto a las métricas que lo alimentan, para que cambie en el mismo PR:

  ```text
  observability/
  ├── grafana/
  │   ├── dashboards/            # api.json, base-de-datos.json, seguridad-negocio.json
  │   └── provisioning/
  │       ├── dashboards.yaml    # provider de tipo file hacia dashboards/
  │       └── alerting/
  │           └── rules.yaml
  └── otelcol/
      ├── oikonomia.yaml         # receiver postgresql y processor tail_sampling, reutilizables
      └── lgtm.yaml              # solo desarrollo: los cablea en los pipelines de lgtm
  ```

- **Contrato de datasources:** los dashboards y las alertas referencian los datasources por UID fijo: `prometheus`,
  `tempo` y `loki`. Cualquier entorno debe provisionarlos con esos UIDs. `grafana/otel-lgtm` ya los usa, así que en
  desarrollo no se provisiona ningún datasource.
- **Histogramas:** `management.metrics.distribution.percentiles-histogram` a `true` para `http.server.requests`,
  `spring.data.repository.invocations`, `hikaricp.connections.acquire` y el timer de consultas de
  datasource-micrometer. Buckets fijos (histograma explícito): sirven en cualquier Prometheus sin activar native
  histograms. Sin ellos, OTLP solo exporta cuenta, suma y máximo, y no hay percentiles.
- **Exemplars:** sin código. Boot autoconfigura el `ExemplarContextProvider` del registry OTLP a partir del tracer, y el
  datasource `prometheus` enlaza el `trace_id` del exemplar con `tempo`.
- **Dashboards (JSON):**
  1. **API:** peticiones por segundo, tasa de 4xx y de 5xx, y latencia p50/p95/p99 por `uri` (`histogram_quantile`
     sobre `http.server.requests`), con exemplars. JVM: heap, GC, hilos y CPU.
  2. **Base de datos:** pool de Hikari (activas, ociosas, pendientes, máximo y tiempo de adquisición), p95 de las
     consultas JDBC y de `spring.data.repository.invocations` por repositorio y método. Servidor PostgreSQL:
     conexiones frente a `max_connections`, cache hit (`blks_hit / (blks_hit + blks_read)`), transacciones por segundo
     (`commits + rollbacks`) y deadlocks.
  3. **Seguridad y negocio:** eventos por `event.action` desde Loki (`event_action` en Loki, que cambia los puntos por
     guiones bajos), con paneles propios para los de seguridad y una tabla con los últimos WARN.
- **Alertas (YAML, Grafana Alerting):**

  | Alerta                             | Condición                                                       | Durante |
  |------------------------------------|-----------------------------------------------------------------|---------|
  | 5xx                                | 5xx / total de `http.server.requests` > 5 %, con ≥ 20 peticiones en 5 min | 5 min   |
  | Latencia                           | p95 de `http.server.requests` > 1 s, con ≥ 20 peticiones en 5 min         | 10 min  |
  | API sin datos                      | Sin métricas de la API (`noDataState: Alerting`)                | 5 min   |
  | Pool de Hikari                     | Activas / máximo > 90 % o pendientes > 0                        | 5 min   |
  | `refresh_token.reuse_detected`     | Al menos uno en los últimos 5 min                               | Al instante |
  | Pico de `user.login.failed`        | Más de 20 en 5 min                                              | Al instante |
  | Pico de `rate_limit.exceeded`      | Más de 50 en 5 min                                              | Al instante |

  Las reglas no definen contact point ni política de notificación: los pone cada entorno.
- **Receiver `postgresql`** en `otelcol/oikonomia.yaml`: endpoint, base de datos, usuario y contraseña por variables del Collector
  (`${env:...}`), y activa las métricas opcionales `postgresql.blks_hit`, `postgresql.blks_read` y
  `postgresql.deadlocks`, que vienen apagadas.
- **Tail sampling** en `otelcol/oikonomia.yaml` (processor `tail_sampling`, `decision_wait: 10s`). Se conserva una
  traza si cumple cualquiera de:
  - algún span con estado `ERROR` o con `outcome` = `SERVER_ERROR` (un `500` resuelto por `GlobalExceptionHandler`
    no siempre marca el span como error);
  - dura más de 1 s (el umbral de la alerta de latencia);
  - cae en el 10 % probabilístico del resto.
- **API:** `TRACING_SAMPLING_PROBABILITY` pasa a `1.0` por defecto en `application.yaml` y desaparece el ajuste de
  `application-dev.yaml`: la API manda todas las trazas y el Collector decide. Bajar la variable solo tiene sentido en
  un entorno cuyo Collector no haga tail sampling.
- **Compose:** el servicio `lgtm` monta solo los archivos propios, nunca `provisioning/` entero (taparía los
  datasources y el provider de la imagen): `dashboards.yaml` en `.../provisioning/dashboards/oikonomia.yaml`, `rules.yaml`
  en `.../provisioning/alerting/oikonomia-rules.yaml` y la carpeta `dashboards/` en `/otel-lgtm/oikonomia/dashboards`.
  Los dos YAML del Collector se añaden con `OTELCOL_EXTRA_ARGS` (`--config` repetido, después del de la imagen).
  Al combinar archivos el Collector **sobrescribe las listas**, así que `lgtm.yaml` repite completas
  `traces.processors` y `metrics.receivers`. El receiver usa `DB_USERNAME` y `DB_PASSWORD` de `.env` y se conecta a
  `postgres:5432`; `lgtm` espera a que `postgres` esté sano.
- README: contrato de datasources, cómo editar un dashboard (editarlo en Grafana, exportar el JSON sin "Export for
  sharing externally", que cambia los UIDs por variables, sustituir el archivo y commitearlo) y el nuevo muestreo.
  `.env.example` y `AGENTS.md`: el nuevo valor por defecto.

### Fuera de alcance

- Contact points, políticas de notificación y silencios: son de cada entorno.
- Provisionar datasources: los da `lgtm` en desarrollo y cada entorno en el suyo, respetando el contrato.
- Desplegar el Collector o Grafana de producción (`oikonomia-deploy`). De aquí solo se reutiliza
  `otelcol/oikonomia.yaml`.
- Un usuario de base de datos para el receiver en desarrollo: reutiliza el de la API. En producción debe ser uno
  propio con el rol `pg_monitor`.
- Un test que compruebe que las métricas de los dashboards existen: basta con que convivan en el repo y cambien en el
  mismo PR.
- Generar los dashboards desde código (Grafonnet, Grafana Foundation SDK).
- Native histograms (histograma exponencial): menos series, pero obliga a activarlos en cada Prometheus.
- Alertas sobre trazas (Tempo): las métricas y los logs cubren los casos.

### Comportamiento y casos borde

- **Exemplars y logs hacia trazas descartadas:** la API muestrea al 100 %, así que todo punto de latencia y todo log
  llevan un `trace_id`, pero el Collector descarta ~90 % de las trazas sanas. El enlace desde un exemplar o un log
  puede no encontrar la traza. Las de error y las lentas, que son las que se investigan, sí están siempre.
- **Memoria del Collector:** el tail sampling retiene cada traza `decision_wait` (10 s) antes de decidir. Con el
  tráfico de esta API es despreciable; si crece, se ajusta `num_traces`.
- **Varias réplicas del Collector:** el tail sampling necesita todos los spans de una traza en la misma instancia. Hoy
  hay una; con varias haría falta el `loadbalancing` exporter delante.
- **Más carga hacia el Collector:** la API exporta todos los spans en lugar del 10 %. El exportador va en lotes y
  descarta lo que no puede enviar, como en #82: la API no se bloquea.
- **Cardinalidad de los histogramas:** cada combinación de `method`, `uri`, `status`, `outcome` y `exception` suma
  ~70 series de buckets. Las `uri` son plantillas (`/api/v1/categories/{id}`), no rutas concretas, así que el número
  queda acotado.
- **API sin datos:** si `lgtm` se levanta sin la API, la alerta pasa a `Alerting` tras 5 min. Es lo esperado. Mide una
  métrica de JVM (`jvm.threads.live`) y no `http.server.requests`: las probes de health no entran ahí y sin tráfico no
  habría serie.
- **Unidades:** Prometheus recibe los timers en milisegundos (`http_server_requests_milliseconds_bucket`); los
  umbrales de latencia están en ms. Las métricas de la API llevan `job="oikonomia-api"`; las de PostgreSQL, no.
- **Recargar:** `lgtm` lee dashboards y alertas al arrancar; para ver un cambio hay que recrearlo
  (`up -d --force-recreate lgtm`, que borra los datos de desarrollo).
- **Tráfico mínimo:** las alertas de 5xx y latencia exigen al menos 20 peticiones en 5 min; con menos, un solo error
  o una petición lenta bastaría para dispararlas. Si genera ruido o silencia de más, se ajusta ese número en
  `rules.yaml`.
- **Picos:** los umbrales de `user.login.failed` y `rate_limit.exceeded` son fijos y pensados para el tráfico actual.
  Se revisan si generan ruido.
- **Contact point:** sin uno configurado, las alertas se ven como `Firing` en Grafana pero no notifican a nadie.
- **Datos sensibles:** las consultas de Loki filtran y agrupan por `event_action`, `event_reason` y
  `rate_limit_policy`; los paneles no muestran más campos que los que ya exportan los logs (solo IDs).
- Las métricas del servidor PostgreSQL entran por el Collector, no por la API: sin perfil `otel` también llegan si
  `lgtm` está arriba.

### Criterios de aceptación

- [x] Al levantar `docker compose --profile observability up -d`, los tres dashboards y las alertas aparecen solos en
      Grafana.
- [x] Los paneles muestran datos tras usar la API con el perfil `dev,otel`, incluidas las métricas `postgresql.*`.
- [x] Un punto del panel de latencia lleva a su traza en Tempo.
- [x] Reusar un refresh token dispara la alerta `refresh_token.reuse_detected`.
- [x] Una petición que responde `500` siempre tiene su traza en Tempo; de las que responden `2xx` y tardan menos de
      1 s se conserva ~10 %.
- [x] Sin `TRACING_SAMPLING_PROBABILITY`, la API muestrea al `1.0`, también sin `dev`.
- [x] Se exportan como histograma `http.server.requests`, `spring.data.repository.invocations`,
      `hikaricp.connections.acquire` y el timer de JDBC.
- [x] El README documenta el contrato de datasources y cómo editar un dashboard.
- [x] `./mvnw verify` pasa.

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
| `TRACING_SAMPLING_PROBABILITY` | `1.0` (desde #83)       | Proporción de trazas muestreadas en la API   |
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
