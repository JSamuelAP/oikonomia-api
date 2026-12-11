# Oikonomía API

[![CI](https://github.com/JSamuelAP/oikonomia-api/actions/workflows/ci.yml/badge.svg)](https://github.com/JSamuelAP/oikonomia-api/actions/workflows/ci.yml)
[![CodeQL](https://github.com/JSamuelAP/oikonomia-api/actions/workflows/codeql.yml/badge.svg)](https://github.com/JSamuelAP/oikonomia-api/actions/workflows/codeql.yml)
[![Release](https://img.shields.io/github/v/release/JSamuelAP/oikonomia-api)](https://github.com/JSamuelAP/oikonomia-api/releases/latest)
[![Licencia: MIT](https://img.shields.io/badge/licencia-MIT-blue)](LICENSE)

Oikonomía es la app con la que llevo el control de mis ingresos, gastos y presupuestos mensuales. Este repositorio es
su API REST: un monolito modular con Spring Boot, arquitectura hexagonal y autenticación con JWT. La construí para
resolver un problema propio y como proyecto de portafolio: si llegaste aquí para conocer mi trabajo, en cada sección
explico qué decidí y por qué.

![Captura de pantalla de la página de transacciones](docs/images/frontend-overview.png)

## Contenido

- [Sobre el proyecto](#sobre-el-proyecto)
- [Stack](#stack)
- [Arquitectura](#arquitectura)
- [Estructura del código](#estructura-del-código)
- [Modelo de datos](#modelo-de-datos)
- [Seguridad](#seguridad)
- [API](#api)
- [Observabilidad](#observabilidad)
- [Pruebas](#pruebas)
- [Calidad y CI/CD](#calidad-y-cicd)
- [Desarrollo con agentes](#desarrollo-con-agentes)
- [Primeros pasos](#primeros-pasos)
- [Roadmap](#roadmap)
- [Frontend](#frontend)
- [Retos técnicos y lecciones aprendidas](#retos-técnicos-y-lecciones-aprendidas)
- [Contacto](#contacto)
- [Licencia](#licencia)

## Sobre el proyecto

Saber cuánto ganas y cuánto gastas es importante. Yo llevaba el seguimiento de mis gastos e ingresos en un Excel con
una tabla y gráficos. Al principio era suficiente, pero empezaron a surgir detalles que me incomodaban:

- **No era responsivo:** solo me resultaba cómodo usarlo en mi computadora.
- **Bugs:** agregar categorías nuevas producía el típico error de desbordamiento. Constantemente tenía que hacer ajustes
  para soportar un rango mayor de celdas.
- **La tabla crecía:** no podía filtrar las transacciones por mes porque rompía las gráficas y los cálculos.
- **La más importante:** venció la licencia que me proporcionaba mi universidad, y no quería rehacer la plantilla en
  otra alternativa.

La mayoría de los problemas sencillos se resuelven con una hoja de cálculo (si sabes hacerlo bien), pero esta vez me di
cuenta de que tenía un problema real. Era mío, pero también me servía para tener un proyecto útil en mi portafolio y
poner en práctica mis habilidades como ingeniero de software.

Ahora me concentro en tener listo un MVP en lugar de buscar el proyecto perfecto. Mi idea es usar sus funcionalidades
básicas, darme cuenta de qué le falta y qué sería útil, y proponer cambios absurdos (ventajas de ser mi propio usuario).
Lo que tengo pensado está en el [Roadmap](#roadmap).

### Funcionalidades

- Registro de usuarios, inicio y cierre de sesión.
- Gestión de categorías de ingresos y gastos.
- Gestión de transacciones por mes y balance mensual.
- Gestión de presupuestos mensuales por categoría y su balance.

## Stack

| Capa                  | Tecnología                                   | Por qué la elegí                                                                                                                  |
|-----------------------|----------------------------------------------|-----------------------------------------------------------------------------------------------------------------------------------|
| Lenguaje y framework  | Java 25, Spring Boot 4, Maven                | Java es mi lenguaje principal para el backend.                                                                                    |
| Arquitectura          | Spring Modulith                              | Me permite aplicar el monolito modular y verificar en una prueba que ningún módulo cruce los límites de otro.                     |
| Base de datos         | PostgreSQL 18, Flyway                        | No conocía PostgreSQL y fue una buena oportunidad para aprenderlo. Con Flyway versiono el esquema junto al código.                |
| Mapeo                 | MapStruct, Lombok                            | Genero en compilación los mappers entre capas y el código repetitivo.                                                             |
| Seguridad             | Spring Security, JJWT, Bucket4j, Caffeine    | Autenticación sin estado con JWT y rate limiting en memoria, sin depender de otro servicio.                                       |
| Documentación de API  | springdoc-openapi (Swagger UI)               | Genera la especificación OpenAPI a partir de los controladores.                                                                   |
| Pruebas               | JUnit 5, Mockito, AssertJ, Testcontainers    | Testcontainers me facilita mucho las pruebas contra una base de datos real. Elegí AssertJ porque su API se lee con más naturalidad. |
| Calidad de código     | Spotless, Checkstyle, PMD                    | Me ayudan a mantener el código formateado y a detectar posibles bugs.                                                             |
| Observabilidad        | OpenTelemetry, Micrometer, Grafana LGTM      | Exporto trazas, métricas y logs por OTLP y no me ato a un proveedor: el backend se elige fuera de la API.                         |
| DevOps                | GitHub Actions, Docker                       | CI en cada PR y una imagen lista para el día que despliegue.                                                                      |

## Arquitectura

A grandes rasgos, sigo la arquitectura cliente-servidor: esta API REST y una [aplicación web](#frontend).

Era tentador usar microservicios para mostrar un proyecto complejo, pero era demasiado para un proyecto personal.
Analicé mi problema y concluí que lo mejor era un monolito modular. Cada módulo es independiente; cuando uno necesita
datos de otro, los pide a través de un puerto propio que se conecta con la interfaz pública del otro módulo:

```mermaid
flowchart LR
    user["user<br/>usuarios y autenticación"]
    category["category<br/>categorías"]
    transaction["transaction<br/>transacciones"]
    budget["budget<br/>presupuestos"]
    shared["shared<br/>kernel compartido (módulo abierto)"]

    transaction -- CategoryLookupPort --> category
    budget -- CategoryLookupPort --> category
    budget -- TransactionTotalsLookupPort --> transaction
    user & category & transaction & budget -.-> shared
```

`transaction` y `budget` tienen cada uno su propio `CategoryLookupPort`, aunque sean idénticos: cada módulo es dueño de
su contrato. `ModularityTest` verifica estos límites en cada build.

Dentro de cada módulo sigo la arquitectura hexagonal, porque me gusta mantener la infraestructura separada de la lógica
de negocio. Además, deja el código mejor preparado para los cambios que tengo planeados:

```mermaid
flowchart LR
    rest["infrastructure/in/rest<br/>controladores y DTOs"]
    portIn["domain/port/in<br/>casos de uso"]
    service["application/service<br/>implementación"]
    portOut["domain/port/out<br/>puertos de salida"]
    persistence["infrastructure/out/persistence<br/>adaptadores JPA"]

    rest --> portIn --> service --> portOut --> persistence
```

## Estructura del código

```text
.
├── .github/
│   ├── ISSUE_TEMPLATE/                       Formularios de issues
│   ├── workflows/
│   │   ├── ci.yml                            Pipeline de CI
│   │   └── codeql.yml                        Análisis de seguridad
│   ├── dependabot.yml                        Actualizaciones de dependencias
│   └── pull_request_template.md              Plantilla de PR
├── .claude/                                  Configuración de Claude Code (permisos y reglas por ruta)
├── .githooks/                                Hooks pre-commit y pre-push
├── config/                                   Reglas de Checkstyle, PMD y Spotless
├── docs/
│   ├── images/                               Diagramas y capturas
│   └── specs/                                Specs de features y plantilla
├── observability/                            Dashboards y alertas de Grafana y config del Collector
├── src/
│   ├── main/
│   │   ├── java/dev/jsamuelap/oikonomiaapi/
│   │   │   ├── user/                         Autenticación y usuarios
│   │   │   │   ├── application/service/      Implementaciones de los casos de uso
│   │   │   │   ├── domain/
│   │   │   │   │   ├── exception/            Excepciones de dominio
│   │   │   │   │   ├── model/                Entidades de dominio con lógica de negocio
│   │   │   │   │   └── port/
│   │   │   │   │       ├── in/               Casos de uso y comandos
│   │   │   │   │       └── out/              Puertos de salida
│   │   │   │   └── infrastructure/
│   │   │   │       ├── in/rest/              Controladores, DTOs y mappers
│   │   │   │       └── out/persistence/jpa/  Adaptadores, repositorios, entidades JPA y mappers
│   │   │   ├── category/
│   │   │   ├── transaction/
│   │   │   ├── budget/
│   │   │   └── shared/                       Kernel compartido (módulo abierto)
│   │   └── resources/
│   │       ├── application.yaml              Configuración base y perfiles
│   │       ├── messages.properties           Mensajes en español de los errores de Spring
│   │       └── db/migration/                 Migraciones de Flyway
│   └── test/java/                            Pruebas (espejo de main)
├── AGENTS.md                                 Instrucciones para agentes de código
├── SECURITY.md                               Política de seguridad
├── Dockerfile
├── docker-compose.yml
├── .env.example
└── pom.xml
```

## Modelo de datos

En el código, las entidades JPA no reflejan las relaciones porque viven en módulos separados: guardan el UUID del otro
módulo. En la base de datos sí declaro las relaciones:

![Diagrama de base de datos](docs/images/database-diagram.svg)

Características:

- Campos de auditoría
- Soft delete
- Índices `UNIQUE` parciales para poder reutilizar nombres tras una eliminación lógica
- `TYPE ENUM` nativo para el tipo de flujo
- `CHECK` para asegurar reglas de negocio
- Migraciones versionadas con Flyway

## Seguridad

Uso JSON Web Tokens para autenticar sin estado:

- **Access token:** dura 15 minutos. El cliente lo envía en la cabecera `Authorization: Bearer` y el frontend lo guarda
  solo en memoria.
- **Refresh token:** dura 30 días y sirve para emitir un access token nuevo. Viaja en la cookie `refresh_token`
  (`HttpOnly`, `SameSite=Strict`, `Path=/api/v1/auth` y `Secure` fuera del perfil `dev`) y en la base de datos guardo
  solo su hash.

Este es el ciclo de vida de una sesión, incluido lo que hago si alguien reutiliza un refresh token robado:

```mermaid
sequenceDiagram
    actor U as Usuario
    actor X as Atacante
    participant A as API
    participant DB as PostgreSQL

    U->>A: POST /auth/login (email y contraseña)
    A->>DB: Guarda el hash del refresh R1
    A-->>U: Access token + cookie R1
    Note over U,A: El access token expira
    U->>A: POST /auth/refresh (cookie R1)
    A->>DB: Marca R1 como reemplazado por R2 y guarda R2
    A-->>U: Access token nuevo + cookie R2
    X->>A: POST /auth/refresh (R1, ya rotado)
    A->>DB: Revoca todos los refresh tokens del usuario
    A-->>X: 401
    U->>A: POST /auth/refresh (cookie R2)
    A-->>U: 401: el usuario vuelve a iniciar sesión
```

| Amenaza                             | Mitigación                                                                                                                                                                                                              |
|-------------------------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Robo de tokens por XSS              | El refresh token va en una cookie `HttpOnly` que JavaScript no puede leer, y el access token vive en la memoria del frontend, nunca en `localStorage`.                                                                 |
| CSRF                                | Deshabilité la protección CSRF de Spring porque la API es stateless y autentica con `Authorization: Bearer`, que el navegador no adjunta solo. La cookie del refresh usa `SameSite=Strict` y su `Path` está acotado a `/api/v1/auth`. Si algún día autentico otros endpoints con cookies, la reactivo. |
| Refresh token robado                | Roto el refresh token en cada uso. Si alguien usa uno ya rotado, revoco todas las sesiones del usuario.                                                                                                                |
| Usar un token de otro tipo          | El filtro JWT valida el claim `type`: un refresh token no sirve como access token.                                                                                                                                      |
| Base de datos filtrada              | Guardo las contraseñas con BCrypt y los refresh tokens como hash SHA-256.                                                                                                                                               |
| Enumeración de usuarios             | Un login incorrecto no distingue si falló el email o la contraseña.                                                                                                                                                     |
| Ataque de temporización en el login | Si el email no existe, comparo la contraseña contra un hash BCrypt ficticio que genero al arrancar. Así ambos casos ejecutan BCrypt, tardan lo mismo y el tiempo de respuesta no revela si el email está registrado.   |
| Acceso a datos de otro usuario      | Todas las consultas filtran por el `id` del usuario autenticado.                                                                                                                                                        |
| Fuerza bruta y abuso de la API      | Limito las solicitudes con Bucket4j y Caffeine ([tabla abajo](#rate-limiting)).                                                                                                                                         |
| Vulnerabilidades en el código       | CodeQL analiza el código Java y los workflows (ver [Calidad y CI/CD](#calidad-y-cicd)).                                                                                                                                 |
| Cadena de suministro                | Fijo por commit SHA las acciones de terceros (`docker/*` y release-please), porque un tag puede moverse o comprometerse. Las de GitHub (`actions/*`, `github/*`) van por tag mayor. Dependabot las mantiene al día.    |

### Rate limiting

| Ruta                         | Límite                                         | Clave                                     |
|------------------------------|------------------------------------------------|-------------------------------------------|
| `POST /api/v1/auth/login`    | 5 solicitudes, recarga de 5 cada 15 minutos    | IP                                        |
| `POST /api/v1/auth/signup`   | 5 solicitudes, recarga de 5 cada hora          | IP                                        |
| `POST /api/v1/auth/refresh`  | 10 solicitudes, recarga de 10 cada minuto      | IP                                        |
| Resto de `/api/**`           | 120 solicitudes, recarga de 120 cada minuto    | `id` del usuario con sesión; IP sin ella  |

- El filtro corre después del filtro JWT, para conocer al usuario autenticado.
- Cada respuesta de estas rutas, de éxito o de error, incluye `RateLimit-Limit`, `RateLimit-Remaining` y
  `RateLimit-Reset`. Al superar el límite respondo `429` con
  `Retry-After`.
- Los preflight `OPTIONS` de CORS no consumen tokens.
- Solo limito las rutas bajo `/api/**`: Swagger y actuator quedan fuera.

### Logs

- Los logs no muestran datos sensibles: ni emails, ni contraseñas, ni tokens, ni montos.
- Ignoro las cabeceras `traceparent` y `b3` del cliente, para que no pueda elegir el `trace.id` de sus peticiones.

Para reportar una vulnerabilidad, consulta la [política de seguridad](SECURITY.md). El repositorio acepta reportes
privados de vulnerabilidades.

## API

Documento la API con OpenAPI. Swagger UI solo está disponible en local, con el perfil `dev`:
[http://localhost:8081/swagger-ui/index.html](http://localhost:8081/swagger-ui/index.html). En producción lo dejo
deshabilitado.

![Captura de pantalla de la API en Swagger UI](docs/images/swagger-ui-overview.png)

| Método   | Ruta                                          | Descripción                                                   |
|----------|-----------------------------------------------|---------------------------------------------------------------|
| `POST`   | `/api/v1/auth/signup`                         | Registrar un usuario                                          |
| `POST`   | `/api/v1/auth/login`                          | Iniciar sesión: devuelve el access token y la cookie refresh  |
| `POST`   | `/api/v1/auth/refresh`                        | Emitir un access token nuevo y rotar la cookie refresh        |
| `POST`   | `/api/v1/auth/logout`                         | Cerrar sesión: revoca los refresh tokens del usuario          |
| `GET`    | `/api/v1/users/me`                            | Perfil del usuario autenticado                                |
| `GET`    | `/api/v1/categories`                          | Listar categorías                                             |
| `GET`    | `/api/v1/categories/{id}`                     | Detalle de una categoría                                      |
| `POST`   | `/api/v1/categories`                          | Crear una categoría                                           |
| `PUT`    | `/api/v1/categories/{id}`                     | Renombrar una categoría                                       |
| `DELETE` | `/api/v1/categories/{id}`                     | Eliminar una categoría                                        |
| `GET`    | `/api/v1/transactions?month=yyyy-MM`          | Listar las transacciones de un mes                            |
| `GET`    | `/api/v1/transactions/{id}`                   | Detalle de una transacción                                    |
| `POST`   | `/api/v1/transactions`                        | Crear una transacción                                         |
| `PUT`    | `/api/v1/transactions/{id}`                   | Actualizar una transacción                                    |
| `DELETE` | `/api/v1/transactions/{id}`                   | Eliminar una transacción                                      |
| `GET`    | `/api/v1/transactions/balance?month=yyyy-MM`  | Ingresos, gastos y balance del mes                            |
| `GET`    | `/api/v1/monthly-budgets?month=yyyy-MM`       | Listar los presupuestos de un mes                             |
| `GET`    | `/api/v1/monthly-budgets/{id}`                | Detalle de un presupuesto                                     |
| `POST`   | `/api/v1/monthly-budgets`                     | Crear un presupuesto                                          |
| `PUT`    | `/api/v1/monthly-budgets/{id}`                | Actualizar un presupuesto                                     |
| `DELETE` | `/api/v1/monthly-budgets/{id}`                | Eliminar un presupuesto                                       |
| `GET`    | `/api/v1/monthly-budgets/balance?month=yyyy-MM` | Ingresos y gastos presupuestados contra reales del mes      |

Todas las rutas excepto `signup`, `login` y `refresh` requieren un access token.

Convenciones que sigo:

- Rutas versionadas y anidadas.
- Recursos con sustantivos, no verbos.
- Errores con `ProblemDetail` (RFC 9457) y mensajes en español, también los de Spring (`messages.properties`): una ruta
  inexistente responde `404`, un método no permitido `405`, un formato de respuesta no disponible `406` y un
  `Content-Type` no soportado `415`.
- `POST` no devuelve el recurso: responde `201` con la cabecera `Location` (URI relativo) que apunta a él.
- `PUT` y `DELETE` responden `204`.
- Crear un duplicado responde `409`, también si dos solicitudes llegan a la vez; leer, modificar o borrar un recurso ya
  borrado responde `404`.
- Los `401` incluyen `WWW-Authenticate: Bearer` (RFC 9110).
- Para clientes en otro origen, CORS expone `Location`, `WWW-Authenticate`, `Retry-After` y las cabeceras
  `RateLimit-*`.

## Observabilidad

La API escribe sus logs en stdout como JSON en formato ECS; con el perfil `dev` salen en texto. Las líneas de una
petición comparten `trace.id` y llevan su `span.id` y, si hay sesión, el `user.id`, así puedo seguirla de principio a
fin.

Registro las operaciones de escritura y los sucesos de autenticación y abuso, marcados con `event.action` para poder
filtrarlos.

Con el perfil `otel` exporto trazas, métricas y logs por OTLP/HTTP; sin él no sale nada de la API salvo stdout. Las
trazas cubren la petición HTTP, los módulos y cada consulta SQL (sin los valores de los parámetros). La API solo habla
OTLP, así que el backend se elige fuera de ella. Para verlo en local con Grafana:

```bash
docker compose --profile observability up -d
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev,otel
```

Grafana queda en [http://localhost:3000](http://localhost:3000). Si la API también corre en Docker, usa
`SPRING_PROFILES_ACTIVE=dev,otel` y añade `--profile app`. En compose el destino está fijo en `http://lgtm:4318`: el
`OTLP_ENDPOINT` de `.env` se ignora.

`/actuator/health`, `/actuator/health/liveness` y `/actuator/health/readiness` son públicos y solo devuelven el estado;
el resto de Actuator no está expuesto.

### Dashboards, alertas y muestreo

Con `lgtm` arriba, Grafana trae solos tres dashboards (API, Base de datos, Seguridad y negocio) y siete alertas. Viven
como código en [`observability/`](observability), junto a las métricas que los alimentan. Las alertas no definen
contact point: sin uno configurado se ven como `Firing` en Grafana pero no notifican a nadie.

![Captura de pantalla del dashboard de la API en Grafana](docs/images/grafana-dashboard-api.png)

La API manda todas las trazas y el Collector decide (tail sampling, en `observability/otelcol/oikonomia.yaml`):
conserva las que tienen un span en `ERROR` o una respuesta `5xx`, las que tardan más de 1 s y el 10 % del resto. Por eso
el enlace de un log o de un punto de latencia a su traza puede no encontrar nada si la petición fue sana.

> **Importante al desplegar con el perfil `otel`:** el Collector del entorno debe tener el processor `tail_sampling`
> (puedes reutilizar `observability/otelcol/oikonomia.yaml`). Si no lo tiene, recibirá el 100 % de las trazas. En ese
> caso baja `TRACING_SAMPLING_PROBABILITY` (p. ej. `0.1`), sabiendo que así se pierden también las trazas de error.

**Contrato de datasources.** Dashboards y alertas referencian los datasources por UID fijo: `prometheus`, `tempo` y
`loki`. Cualquier entorno debe provisionarlos con esos UIDs; `grafana/otel-lgtm` ya lo hace.

**Editar un dashboard.**

1. Edítalo en Grafana (no se puede guardar ahí: el JSON del repo es la fuente de verdad).
2. Expórtalo como JSON **sin** «Export for sharing externally»: esa opción cambia los UIDs de los datasources por
   variables.
3. Sustituye el archivo de `observability/grafana/dashboards/` y haz commit.
4. Recrea `lgtm` para recargarlo: `docker compose --profile observability up -d --force-recreate lgtm` (borra los datos
   de telemetría de desarrollo).

El alcance completo está en la [spec de observabilidad](docs/specs/observabilidad.md).

### Nota personal

La mayor parte de la implementación de la telemetría la hizo la IA. Aun así, leí los planes, revisé el código generado
e hice algunos ajustes; también aproveché y acepté recomendaciones sobre temas que desconozco.

Creo que la observabilidad aporta mucho valor cuando se sabe qué medir y hay muchos servicios y usuarios. Para una
aplicación tan pequeña como esta quizá no sea necesaria, pero me sirvió para conocer el ecosistema.

Mi objetivo original era aprender sobre observabilidad, pero cuanto más código aceptaba del agente, más me daba cuenta
de todo lo que desconozco. La observabilidad no es solo generar logs útiles: hay todo un mundo de conceptos y
herramientas que espero ir puliendo con el tiempo.

## Pruebas

Más de 600 pruebas:

| Tipo                   | Herramientas                        | Qué valida                                                                                                                       |
|------------------------|-------------------------------------|----------------------------------------------------------------------------------------------------------------------------------|
| Unitarias de dominio   | JUnit 5, AssertJ                    | Invariantes de los modelos de dominio y reglas compartidas (dinero, periodos, JWT, rate limit).                                 |
| Unitarias de servicios | JUnit 5, Mockito, AssertJ           | Casos de uso aislados de la infraestructura, incluido que el login ejecute BCrypt aunque el email no exista.                     |
| Persistencia           | Testcontainers (PostgreSQL 18)      | Consultas, restricciones y modificaciones de los adaptadores contra una base de datos real.                                      |
| Extremo a extremo      | RestTestClient, Testcontainers      | La autenticación (`AuthenticationFlowTest`), el rate limit (`RateLimitFlowTest`), el manejo de errores (`ErrorHandlingFlowTest`), los logs (`LoggingFlowTest`), Actuator (`ActuatorFlowTest`), la exportación con OpenTelemetry (`OtelExportFlowTest`) y, de categorías, presupuestos y transacciones, las operaciones ya cubiertas y sus cabeceras de respuesta. |
| Configuración          | JUnit 5, AssertJ                    | Los valores de `application.yaml` y que dashboards y alertas respeten el contrato de datasources.                                |
| Arquitectura           | Spring Modulith                     | Que ningún módulo use algo de otro fuera de su interfaz pública ni haya ciclos (`ModularityTest`).                               |

Considero que esta parte es una de las más importantes. Aprendí a diseñar pruebas, a cubrir todos los casos posibles y
a mockear objetos. También me ayudó a descubrir bugs y problemas de seguridad. Ahora, cada vez que toco algo, ejecuto
las pruebas y me aseguro de que todo sigue funcionando.

## Calidad y CI/CD

Me gusta que las decisiones de formato y estilo las tomen las herramientas. Así las integré en mi flujo:

- **Hooks locales:** `pre-commit` valida el formato con Spotless y `pre-push` ejecuta `./mvnw verify`.
- **CI:** en cada PR a `main` y en cada push a `main`, GitHub Actions ejecuta `verify` (Spotless, Checkstyle, pruebas
  con Testcontainers y PMD) y después construye la imagen de Docker. Si una prueba falla, publica los reportes.
- **CodeQL:** analiza el código Java y los workflows en cada push y PR a `main`, cada semana y bajo demanda.
- **Dependabot:** cada semana abre PRs para actualizar las dependencias de Maven, las acciones de GitHub Actions y las
  imágenes de Docker (`Dockerfile` y `docker-compose.yml`).
- **Releases:** release-please lee los títulos de los PR (Conventional Commits) y mantiene abierto un Release PR que
  acumula el CHANGELOG y la nueva versión (`fix` sube el patch, `feat` el minor y `!` el major). Al mergearlo crea el
  tag y la GitHub Release, y publica la imagen en GHCR (`ghcr.io/jsamuelap/oikonomia-api`, con tags `X.Y.Z`, `X.Y` y
  `latest`).
- **Docker:** imagen multietapa que aprovecha las capas de Spring Boot y corre con un usuario sin privilegios.
- **Rama `main` protegida:** solo recibe cambios por PR, con el check `verify` en verde, integración con squash e
  historial lineal.
- **Plantillas:** formularios para abrir issues y una plantilla para los PR.

## Desarrollo con agentes

Desarrollo con ayuda de agentes de código, principalmente Claude Code. Me ahorran trabajo mecánico y me dan una segunda
opinión, pero quiero que trabajen con las mismas reglas que yo, así que las instrucciones viven versionadas en el
repositorio: [`AGENTS.md`](AGENTS.md) para cualquier agente y `.claude/` para lo propio de Claude Code.

```mermaid
flowchart LR
    issue[Issue] --> spec[Spec] --> plan[Plan] --> impl["Implementación<br/>+ verify"] --> review["Revisión con<br/>contexto fresco"] --> pr[PR]
```

Todo cambio parte de un issue. Si es una feature, primero la describo en una spec dentro de `docs/specs/`; luego el
agente propone un plan antes de escribir código. La implementación no está lista hasta que `./mvnw verify` pasa, y una
sesión nueva, que no escribió el cambio, lo revisa contra la spec antes del PR. Los detalles (comandos, flujo de git,
decisiones deliberadas y trampas conocidas) están en [`AGENTS.md`](AGENTS.md).

En mi configuración de usuario también uso ponytail, un plugin que empuja al agente a hacer el
cambio más pequeño que resuelve el problema; Context7, para que consulte documentación actualizada de las librerías; y
el plugin LSP de Java. El repositorio no depende de ellos.

## Primeros pasos

Necesitas JDK 25 y Docker (para la base de datos y las pruebas).

```bash
# 1. Crea el archivo de variables de entorno y edita JWT_SECRET y las credenciales de la base de datos
cp .env.example .env

# 2. Levanta PostgreSQL (queda en localhost:5433)
docker compose up -d

# 3. Levanta la API (queda en http://localhost:8081)
./mvnw spring-boot:run
```

En Windows usa `copy` en lugar de `cp` y `./mvnw.cmd` en lugar de `./mvnw`. Si levantas la API desde el IDE, indícale
que use el archivo `.env` y el perfil `dev`.

### Variables de entorno

| Variable                       | Obligatoria | Por defecto             | Descripción                                                   |
|--------------------------------|-------------|-------------------------|---------------------------------------------------------------|
| `JWT_SECRET`                   | Sí          | —                       | Secreto de firma de los JWT, mínimo 32 bytes                  |
| `DB_URL`                       | Sí          | —                       | URL JDBC de PostgreSQL                                        |
| `DB_USERNAME`                  | Sí          | —                       | Usuario de la base de datos                                   |
| `DB_PASSWORD`                  | Sí          | —                       | Contraseña de la base de datos                                |
| `SERVER_PORT`                  | No          | `8081`                  | Puerto de la API                                              |
| `SPRING_PROFILES_ACTIVE`       | No          | —                       | `dev` para desarrollo local; `otel` exporta la telemetría     |
| `OTLP_ENDPOINT`                | No          | `http://localhost:4318` | Destino OTLP por HTTP, con el perfil `otel` (fijo en compose) |
| `TRACING_SAMPLING_PROBABILITY` | No          | `1.0`                   | Trazas que muestrea la API; el Collector decide cuáles guarda |
| `DEPLOYMENT_ENVIRONMENT`       | No          | `local`                 | Entorno que marca la telemetría                               |

### Comandos

| Comando                                                  | Para qué                                                                  |
|----------------------------------------------------------|---------------------------------------------------------------------------|
| `./mvnw verify`                                          | Verificación completa: Spotless, Checkstyle, pruebas y PMD (igual que CI) |
| `./mvnw test -Dtest=NombreClaseTest`                     | Ejecutar una sola clase de pruebas                                        |
| `./mvnw spotless:apply`                                  | Aplicar el formato                                                        |
| `./mvnw -B package -DskipTests`                          | Compilar y empaquetar sin pruebas                                         |
| `./mvnw spring-boot:run -Dspring-boot.run.profiles=dev`  | Levantar la API con el perfil `dev` (en PowerShell, entre comillas el `-D...`) |
| `docker build -t oikonomia-api .`                        | Construir la imagen                                                       |
| `docker pull ghcr.io/jsamuelap/oikonomia-api:latest`     | Descargar la imagen de la última release                                  |
| `docker compose --profile app up -d --build`             | Levantar PostgreSQL y la API en contenedores (API en el puerto 8081)      |
| `docker compose logs -f api`                             | Ver los logs de la API                                                    |
| `docker compose --profile app down -v`                   | Detener todo y borrar los datos                                           |
| `docker compose up -d lgtm`                              | Levantar Grafana LGTM y PostgreSQL (Grafana en el puerto 3000)            |
| `docker compose stop lgtm`                               | Detener Grafana LGTM (`down -v` de arriba no lo detiene)                  |

## Roadmap

- **Funcionalidad:** gráficas y autenticación con Google.
- **Seguridad:** revocar el access token (hoy sigue vigente hasta que expira), cerrar una sola sesión en el logout (hoy
  cierra todas), un rate limit distribuido (hoy los buckets viven en memoria: son por instancia y se reinician con la
  aplicación) y obtener la IP real del cliente detrás de un proxy (hoy uso la IP de la conexión, así que detrás de un
  proxy todos los clientes compartirían el mismo límite).
- **Operación:** despliegue continuo (CD).
- **Proceso:** cobertura de pruebas con JaCoCo y su badge; `CONTRIBUTING.md`.
- **Pruebas:** completar las de extremo a extremo. Hoy cubren autenticación, rate limit, la actualización de
  categorías, la creación de los tres recursos y el borrado repetido de los tres; falta el resto de operaciones.

## Frontend

[Repositorio](https://github.com/JSamuelAP/oikonomia-ui) del cliente web, construido con Angular 22, PrimeNG,
TailwindCSS y Signal Forms. Esta API funciona con la app a partir de su versión __v1.0.0__.

## Retos técnicos y lecciones aprendidas

| Problema                                        | Causa                                                                           | Solución                                                                        |
|-------------------------------------------------|---------------------------------------------------------------------------------|---------------------------------------------------------------------------------|
| La revocación de sesiones por reuso se deshacía | Lanzaba una excepción que después revertía la transacción                       | `noRollbackFor` en el caso de uso y una prueba de extremo a extremo que lo fija |
| `INSERT` en lugar de `UPDATE` al guardar        | El dominio genera el UUID, así que Hibernate creía que la entidad ya existía    | `Persistable` con un indicador de entidad nueva                                 |
| Un nombre eliminado no se podía reutilizar      | Restricción `UNIQUE` que contaba también las filas eliminadas                   | Índices únicos parciales                                                        |
| Un módulo dependía de un tipo interno de otro   | Una vista pública exponía un enum del dominio                                   | Exponer solo tipos primitivos y verificar con Modulith                          |
| Una prueba pasaba en local y fallaba en CI      | Un mock sin configurar devolvía `Duration.ZERO` y el reloj de Linux es más fino | Configurar el valor y acertar el rango de fechas                                |
| Diferencias entre Windows y Linux               | Finales de línea y permisos de `mvnw`                                           | `.gitattributes`, `.editorconfig` con eol LF y permiso de ejecución en git      |
| Configurar la carpeta `.githooks/`              | Obligaba al desarrollador a ejecutar otro comando al iniciar                    | Perfil que ejecuta el comando automáticamente                                   |

## Contacto

[![linkedin badge](https://img.shields.io/badge/linkedin-0A66C2?style=for-the-badge&logo=linkedin&logoColor=white)](https://www.linkedin.com/in/jsamuelap/)

[![github badge](https://img.shields.io/badge/github-181717?style=for-the-badge&logo=github&logoColor=white)](https://github.com/JSamuelAP)

[![email badge](https://img.shields.io/badge/email-EA4335?style=for-the-badge&logo=gmail&logoColor=white)](mailto:aldana.samuel.aprogram@gmail.com)

## Licencia

El código fuente de este proyecto tiene la licencia [MIT](LICENSE).

Los recursos visuales (logotipos, imágenes, capturas de pantalla, marca personal) NO están cubiertos por esta licencia:
no los reutilices sin mi permiso explícito.
