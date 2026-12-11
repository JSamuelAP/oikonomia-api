# AGENTS.md

Instrucciones para agentes de código (Claude Code incluido) en este repositorio.

> No crees `CLAUDE.md` ni `CLAUDE.local.md` en el repo: si existen, Claude Code deja de leer este archivo.

## Comandos

En Windows usa `./mvnw.cmd` en lugar de `./mvnw`.

- `./mvnw verify`: verificación completa. Spotless, Checkstyle, tests y PMD. Es lo que corren el hook `pre-push` y
  la CI; debe pasar antes de abrir un PR.
- `./mvnw test -Dtest=NombreClaseTest` o `-Dtest=NombreClaseTest#metodo`: un solo test.
- `./mvnw spotless:apply`: aplica el formato. El hook `pre-commit` ejecuta `./mvnw spotless:check` y rechaza el
  commit si hay diferencias.
- Los tests de persistencia y de extremo a extremo usan Testcontainers: necesitan Docker corriendo.
- `docker compose up -d` levanta solo PostgreSQL para correr la API en local.

## Variables de entorno

Se leen del entorno o de `.env` (copia de `.env.example`, ignorado por git). Nunca escribas valores reales en el
código, los tests ni la documentación.

- `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`: obligatorias, sin valor por defecto.
- `SERVER_PORT`: opcional, por defecto `8081`.
- `OTLP_ENDPOINT`, `TRACING_SAMPLING_PROBABILITY`, `DEPLOYMENT_ENVIRONMENT`: opcionales, para la telemetría del perfil
  `otel`. `TRACING_SAMPLING_PROBABILITY` vale `1.0` por defecto: el Collector hace el tail sampling.

## Flujo de git

1. Todo cambio parte de un issue. Créalo con `gh issue create --project Oikonomia --label <etiqueta>` y verifica que
   quede en la columna `Backlog`; si no, muévelo.
2. Rama desde `main` para ese issue.
3. PR hacia `main` (no admite commits directos) usando la plantilla de `.github/pull_request_template.md` y las
   etiquetas del issue: `gh pr create --label <etiqueta>`.
4. Se integra con squash: el título del PR se convierte en el commit de `main`, así que va en Conventional Commits
   (`feat:`, `fix:`, `refactor:`, `test:`, `docs:`, `ci:`, `chore:`...).

Etiquetas (usa solo las existentes, `gh label list`):

- Una de tipo: `enhancement` (feature), `bug`, `documentation`, `security` o `dependencies`.
- Extras si aplican: `java` si el PR toca código Java, `api`.
- Las de triage (`duplicate`, `invalid`, `wontfix`, `question`...) no se ponen al crear.

## Specs

Las features nuevas se describen en `docs/specs/` antes de implementarse. Sin spec, no hay implementación.

## Decisiones deliberadas (no "simplificar")

- **Cero relaciones JPA entre módulos.** Las entidades de un módulo guardan el UUID de otro módulo, nunca
  `@ManyToOne`/`@OneToMany` hacia él. Los datos de otro módulo se piden a través de su interfaz nombrada.
- **Un puerto propio por consumidor.** `budget` y `transaction` tienen cada uno su `CategoryLookupPort` y su
  `CategorySummary`, aunque sean idénticos. No unificarlos en un tipo compartido: cada módulo es dueño de su contrato.
- **DTOs de create y update separados**, aunque hoy tengan los mismos campos.
- **`Persistable<UUID>` en las entidades JPA.** El dominio genera los IDs; sin el indicador de entidad nueva,
  Spring Data las trataría como existentes (`merge`: un `SELECT` extra y riesgo de sobrescribir una fila).
- **Enums internos fuera de la interfaz nombrada.** `FlowType` es del dominio de `category`; en el borde de la
  interfaz nombrada (`category/domain/port/in`) se convierte a `String`. Ningún tipo interno debe filtrarse a otro
  módulo.

## Trampas conocidas

- `ModularityTest` ejecuta `ApplicationModules.verify()`: falla si un módulo usa algo de otro fuera de su interfaz
  nombrada o si se crea un ciclo. Arregla la dependencia, no el test.
- Los dashboards y alertas de `observability/` dependen de nombres de métricas y de campos de log (`event_action`...):
  si cambias uno, actualiza `observability/` en el mismo PR. Las métricas llegan a Prometheus en milisegundos
  (`*_milliseconds_*`), no en segundos.
- Consultas por mes: rango semiabierto `fecha >= inicioDeMes AND fecha < inicioDelMesSiguiente`. Nunca apliques
  funciones (`EXTRACT`, `date_trunc`, `MONTH()`...) sobre `transaction_date`: invalidan el índice
  `(user_id, transaction_date)`.
