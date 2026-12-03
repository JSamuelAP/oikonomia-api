# Oikonomía API

API REST para llevar el seguimiento de gastos personales. Construida como monolito modular, arquitectura hexagonal y
autenticación con JWT.

## Contenido

- [Sobre el proyecto](#sobre-el-proyecto)
- [Funcionalidades](#funcionalidades)
- [Stack](#stack)
- [Arquitectura](#arquitectura)
- [Estructura del código](#estructura-del-código)
- [Modelo de datos](#modelo-de-datos)
- [Seguridad](#seguridad)
- [API](#api)
- [Pruebas](#pruebas)
- [Calidad y CI/CD](#calidad-y-cicd)
- [Desarrollo con agentes](#desarrollo-con-agentes)
- [Primeros pasos](#primeros-pasos)
- [Comandos](#comandos)
- [Frontend](#frontend)
- [Retos técnicos y lecciones aprendidas](#retos-técnicos-y-lecciones-aprendidas)
- [Contacto](#contacto)
- [Licencia](#licencia)

## Sobre el proyecto

Saber cuánto ganas y cuánto gastas es importante. Mi forma de llevar el seguimiento de mis gastos e ingresos consistía
en un Excel con una tabla y gráficos. En un principio era suficiente, pero comenzaron a surgir detalles que me
incomodaban su uso:

- **No era responsivo:** Me resultaba más cómodo utilizarlo en mi computadora.
- **Bugs:** Agregar nuevas categorías producía el típico error de desbordamiento. Constantemente tenía que hacer ajustes
  para soportar un rango mayor de celdas.
- **La tabla crecía**: No podía filtrar las transacciones por mes porque rompía las gráficas y los cálculos.
- **La más importante**: Venció la licencia que me proporcionaba mi universidad. No quería repetir la plantilla en otra
  alternativa.

La mayoría de problemas sencillos se solucionan con una hoja de cálculo (si se sabe hacerlo bien), pero en esta ocasión,
me di cuenta de que tenía un problema real. Era propio, pero serviría para tener un proyecto útil en mi portafolio y
poner en práctica mis habilidades como ingeniero de software.

Actualmente, me estoy concentrando en tener listo un MVP en lugar de tratar de tener el proyecto perfecto. Mi idea es
usar sus funcionalidades básicas, darme cuenta de que le falta, qué sería útil y proponer cambios absurdos (ventajas de
ser mi propio usuario).

También pienso agregar mejoras a la aplicación, como observabilidad, monitoreo y arreglar detalles de seguridad. Así que
el proyecto seguirá recibiendo actualizaciones de todo tipo.

### Funcionalidades

- Registro de usuarios, inicio y cierre de sesión.
- Gestión de categorías de ingresos y gastos.
- Gestión de transacciones por mes.
- Gestión de presupuestos mensuales por categoría.

Pendientes:

- Gráficas
- Autenticación con Google

## Stack

### Runtime & Framework

Mi lenguaje backend principal es Java. Uso Spring Modulith para aplicar la arquitectura de monolito modular.

![Java 25](https://img.shields.io/badge/Java_25-ED8B00?logo=openjdk&logoColor=white)
![Spring Boot 4](https://img.shields.io/badge/Spring_Boot_4-6DB33F?logo=springboot&logoColor=white)
![Spring Modulith](https://img.shields.io/badge/Spring_Modulith-6DB33F?logo=spring&logoColor=white)
![Maven](https://img.shields.io/badge/Maven-C71A36?logo=apachemaven&logoColor=white)

### Base de Datos

No conozco PostgreSQL, así que fue una buena oportunidad para aprenderlo.

![PostgreSQL 18](https://img.shields.io/badge/PostgreSQL_18-336791?logo=postgresql&logoColor=white)
![Flyway](https://img.shields.io/badge/Flyway-CC0200?logo=flyway&logoColor=white)

### Librerías

![MapStruct](https://img.shields.io/badge/MapStruct-E91E63?logo=mapstruct&logoColor=white)
![Lombok](https://img.shields.io/badge/Lombok-E91E63?logo=lombok&logoColor=white)
![JWT](https://img.shields.io/badge/JWT-000000?logo=jsonwebtokens&logoColor=white)
![OpenApi](https://img.shields.io/badge/OpenAPI_&_Swagger-6BA539?logo=openapiinitiative&logoColor=white)
![Bucket4j](https://img.shields.io/badge/Bucket4j-2E7D32)
![Caffeine](https://img.shields.io/badge/Caffeine-000000)

### Testing

Testcontainers facilita mucho las pruebas con la capa de persistencia. Incluí AssertJ porque me parece más natural leer
su API en lugar de las aserciones de JUnit.

![Testcontainers](https://img.shields.io/badge/Testcontainers-2496ED?logo=docker&logoColor=white)
![JUnit 5](https://img.shields.io/badge/JUnit_5-25A162?logo=junit5&logoColor=white)
![Mockito](https://img.shields.io/badge/Mockito-FF6F61?logo=mockito&logoColor=white)
![AssertJ](https://img.shields.io/badge/AssertJ-E91E63)

### Calidad de Código

Estas herramientas me ayudan a mantener código formateado y a detectar posibles bugs.

![Spotless](https://img.shields.io/badge/Spotless-2C2255?logo=eclipseide&logoColor=white)
![Checkstyle](https://img.shields.io/badge/Checkstyle-000000)
![PMD](https://img.shields.io/badge/PMD-000000)

### DevOps

Dejé un workflow preparado para el día que necesite desplegar un contenedor de Docker.

![GitHub Actions](https://img.shields.io/badge/GitHub_Actions-2088FF?logo=githubactions&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-2496ED?logo=docker&logoColor=white)

## Arquitectura

En pocas palabras, sigo la arquitectura cliente-servidor: una API REST y una aplicación web.

Era tentador utilizar microservicios para mostrar un proyecto complejo, pero también era demasiado para un proyecto
personal. Analicé mi problema y concluí que lo mejor era crear un monolito modular:

- Módulo de usuarios y autenticación
- Módulo de categorías
- Módulo de transacciones
- Módulo de presupuestos
- Módulo shared (abierto para los demás módulos)

Así mantengo una estructura limpia y mantenible, donde cada módulo es independiente. Para que los módulos de
transacciones y presupuestos accedan a la información de las categorías, utilizo puertos `Lookup`.

En un nivel más bajo, sigo la arquitectura hexagonal porque me gusta mantener separada la infraestructura de la lógica
de negocio. Además, me viene perfecto porque así el código está mejor preparado para los futuros cambios que tengo
planeados.

## Estructura del código

```text
.
├── .github/
│   ├── workflows/
│   │   ├── ci.yml                            Pipeline de CI
│   │   └── codeql.yml                        Análisis de seguridad
│   └── dependabot.yml                        Actualizaciones de dependencias
├── .claude/                                  Configuración de Claude Code (permisos y reglas por ruta)
├── .githooks/                                Hooks pre-commit y pre-push
├── config/                                   Reglas de Checkstyle, PMD y Spotless
├── docs/
│   ├── images/                               Diagramas y capturas
│   └── specs/                                Specs de features y plantilla
├── src/
│   ├── main/
│   │   ├── java/com/[paquete]/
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
│   │   │   │       └── out/persistence/jpa/   Adaptadores, repositorios, entidades JPA y mappers
│   │   │   ├── category/
│   │   │   ├── transaction/
│   │   │   ├── budget/
│   │   │   └── shared/                       Kernel compartido (módulo abierto)
│   │   └── resources/
│   │       ├── application.yaml              Configuración base y perfiles
│   │       └── db/migration/                 Migraciones de Flyway
│   └── test/java/                            Pruebas (espejo de main)
├── AGENTS.md                                 Instrucciones para agentes de código
├── Dockerfile
├── docker-compose.yml
├── .env.example
└── pom.xml
```

## Modelo de datos

En el código, las entidades JPA no reflejan las relaciones porque están en módulos separados. La base de datos sí
contiene relaciones:

![Diagrama de base de datos](docs/images/database-diagram.svg)

Características:

- Campos de auditoría
- Soft delete
- Índices `UNIQUE` parciales para permitir reutilizar nombres tras una eliminación lógica
- `TYPE ENUM` nativo para el tipo de flujo
- `CHECK` para asegurar reglas de negocio
- Migraciones versionadas con Flyway

## Seguridad

Utilizo jsonwebtokens para la autenticación sin estado:

- **access token:** se recibe como `Bearer token` para autenticar la petición. Es de corta duración.
- **refresh token:** se maneja como Cookie para emitir un nuevo access token. Tiene mayor duración.

Así manejé algunos problemas de seguridad:

- **Robo de tokens por XSS:** El refresh token se manda como una cookie `HttpOnly`. El refresh token se guarda en la
  memoria del frontend, no en local storage.
- **CSRF:** Se deshabilita la protección CSRF de Spring porque la API es stateless y autentica con el header
  `Authorization: Bearer`, que el navegador no adjunta automáticamente. La cookie del refresh token usa
  `SameSite=Strict` y `Path` acotado a `/api/v1/auth`, así que no se envía en peticiones cross-site. Se debe reactivar
  si se añade autenticación por cookie/sesión en otros endpoints.
- **Refresh token robado:** Se rota el refresh token cuando se usa. Si se detecta que se usa un refresh token ya rotado,
  revoca todas las sesiones.
- **Tipos de tokens**: Se valida el claim `type` en el filtro JWT.
- **Base de datos filtrada:** Las contraseñas se almacenan con BCrypt y los refresh tokens como hash SHA-256.
- **Enumeración de usuarios:** Un login incorrecto no distingue si fue por el email o contraseña.
- **Ataque de temporización en el login:** Si el email no existe, la contraseña se compara contra un hash BCrypt
  ficticio generado al arrancar la aplicación. Así ambos casos ejecutan BCrypt y tardan lo mismo, y el tiempo de
  respuesta no revela si el email está registrado.
- **Rate limiting:** Uso Bucket4j con Caffeine como caché para limitar las solicitudes:
    - **Políticas por defecto:** login 5 solicitudes con recarga de 10 tokens cada 15 min; signup 5 con 5 cada hora;
      refresh 10 con 10 cada minuto; el resto de la API 120 con 120 cada minuto.
    - **Clave por ruta:** login, signup y refresh se limitan por IP; la API por el `id` del usuario cuando hay sesión y
      por IP cuando no la hay. El filtro se ejecuta después del filtro JWT para conocer al usuario autenticado.
    - **Respuestas:** cada respuesta limitada incluye `RateLimit-Limit` y `RateLimit-Remaining`; al superar el límite se
      devuelve `429` con `Retry-After`.
    - **CORS:** los preflight `OPTIONS` no consumen tokens.
    - **Alcance:** solo se limitan las rutas bajo `/api/**`; Swagger, actuator y el resto quedan fuera.
- **Datos del usuario:** Todas las consultas filtran por el `id` del usuario.
- **Análisis estático:** El código se analiza con CodeQL en cada integración (ver [Calidad y CI/CD](#calidad-y-cicd)).
- **Cadena de suministro:** Las acciones de Docker del CI se fijan por commit SHA en lugar de tags, que pueden moverse o
  comprometerse.

Para reportar una vulnerabilidad, consulta la [política de seguridad](SECURITY.md). El repositorio acepta reportes
privados de vulnerabilidades.

Pendientes:

- El access token revocado sigue siendo vigente hasta que expira
- Logout cierra todas las sesiones, no solo una
- Los buckets de rate limit viven en memoria, así que son por instancia y se reinician con la aplicación.

## API

Documentación interactiva con [Swagger](http://localhost:8081/swagger-ui/index.html#/) (deshabilitada en producción).

![Captura de pantalla de la API en Swagger UI](docs/images/swagger-ui-overview.png)

Convenciones:

- Rutas versionadas y anidadas
- Los recursos con sustantivos, no verbos
- `ProblemDetail` para dar formatos a los errores (RFC 9457)
- `POST` no devuelve el recurso, devuelve una cabecera con la ruta del endpoint para obtenerlo
- `PUT` y `DELETE` devuelven `204`
- Las respuestas limitadas incluyen `RateLimit-Limit` y `RateLimit-Remaining`; al exceder el límite se devuelve `429`
  con `Retry-After` y un `ProblemDetail`

## Pruebas

Más de 400 test:

- Pruebas unitarias para validar las invariantes de los modelos de dominio. Utilicé JUnit y AssertJ.
- Pruebas unitarias de servicios. Utilicé Mockito para simular el comportamiento de otros componentes. Incluyen que el
  login ejecute BCrypt aunque el email no exista, para evitar ataques de temporización.
- Pruebas de persistencia en los adaptadores para validar consultas, restricciones y modificaciones en una base de datos
  real. Estas pruebas se ejecutan en Testcontainers.
- Pruebas de extremo a extremo en el flujo completo de autenticación. RestTestClient y Testcontainers me permiten
  levantar un servidor donde probar.
- Pruebas del rate limit: unitarias del filtro y de las propiedades, y una de extremo a extremo que valida cabeceras,
  CORS, preflight y límites por usuario.
- Prueba de arquitectura para validar los límites entre módulos con Spring Modulith.

Considero que esta parte es una de las más importantes. Aprendí a diseñar pruebas, manejar todos los casos posibles y a
mockear objetos. También me ayudó a descubrir bugs y problemas de seguridad. Ahora, cada vez que toco algo, simplemente
ejecuto los test y me aseguro de que todo sigue funcionando.

## Calidad y CI/CD

Me gusta que las decisiones de formateo y codificación las tomen las herramientas. Así la integré en mi flujo de
desarrollo:

- **Hooks locales:** `pre-commit` válida el formato con Spotless. `pre-push` válida codificación y tests.
- **CI:** GitHub Actions ejecuta verify con Testcontainers. Construye la imagen en cada PR a `main` y al integrar.
- **Seguridad:** GitHub Actions ejecuta el análisis estático de CodeQL sobre el código Java y los workflows. Corre en
  cada push/PR a `main`, semanalmente y bajo demanda.
- **Dependabot:** mantiene actualizadas las dependencias de Maven, las acciones de GitHub Actions y las imágenes de
  Docker (`Dockerfile` y `docker-compose.yml`) abriendo pull requests automáticos.
- **Docker:** Multietapa, aprovecho las capas separadas de Spring Boot para optimizar la imagen. Las acciones de
  Docker del CI se fijan por commit SHA (no por tag) para evitar que una versión comprometida inyecte código.
- **CD:** próximamente

La rama `main` no puede recibir commits directamente; deben integrarse mediante pull requests. Incluyo plantillas para
abrir issued y pull requests.

## Desarrollo con agentes

Uso agentes de código (principalmente Claude Code) para desarrollar. Las instrucciones viven en el repositorio para que
cualquier agente trabaje con las mismas reglas.

### Obligatorio (versionado)

- **`AGENTS.md`:** fuente de instrucciones para cualquier agente: comandos, variables de entorno, flujo de git,
  decisiones deliberadas y trampas conocidas.
- **`.claude/`:** lo propio de Claude Code. `settings.json` define los permisos y `rules/` contiene reglas que se
  cargan según la ruta del código que se toca.
- **No crear `CLAUDE.md` ni `CLAUDE.local.md`:** si existen, Claude Code deja de leer `AGENTS.md`.

### Flujo de trabajo

1. **Issue:** se crea en el proyecto con sus etiquetas (`gh issue create --project Oikonomia --label <etiqueta>`) y
   debe quedar en la columna `Backlog`.
2. **Spec:** la feature se describe en `docs/specs/` a partir de la [plantilla](docs/specs/_plantilla.md). Sin spec,
   no hay implementación.
3. **Plan:** el agente propone cómo implementarla antes de escribir código (plan mode si toca más de un módulo).
4. **Implementación con verificación:** `./mvnw verify` debe pasar.
5. **Revisión con contexto fresco:** una sesión nueva, que no implementó el cambio, revisa el diff contra la spec.
6. **PR, CI y squash:** PR hacia `main` con la plantilla y las etiquetas del issue (`gh pr create --label <etiqueta>`),
   CI en verde e integración con squash; el título va en Conventional Commits.

### Opcional (de usuario, no versionado)

Herramientas que uso en mi configuración de usuario. El repositorio no depende de ellas:

- **ponytail:** plugin que empuja al agente a hacer el cambio más pequeño que resuelve el problema.
- **Context7:** servidor MCP con documentación actualizada de librerías.
- **Plugin LSP de Java:** navegación y diagnósticos del código Java para el agente.

## Primeros pasos

### Requisitos

- JDK 25
- Docker para pruebas

### Arranque

Después de clonar el repositorio:

```bash
# Crear archivo de variables de entorno
cp .env.example .env # Unix
copy .env.example .env # PowerShell
# Editar .env con JWT_SECRET y credenciales de la base de datos

# Levantar base de datos
docker compose up -d

# Levantar API
./mvnw spring-boot:run # Unix
./mvnw.cmd spring-boot:run # Windows
# Si se levanta desde el IDE, hay que indicarle que use el archivo .env y el perfil dev
```

La API queda en [http://localhost:8081](http://localhost:8081). Para levantar la API en un contenedor:

```bash
docker compose --profile app up -d --build
```

### Variables de entorno

| Variable                 | Obligatoria | Por defecto | Descripción                                  |
|--------------------------|-------------|-------------|----------------------------------------------|
| `JWT_SECRET`             | Sí          | —           | Secreto de firma de los JWT, mínimo 32 bytes |
| `DB_URL`                 | Sí          | —           | URL JDBC de PostgreSQL                       |
| `DB_USERNAME`            | Sí          | —           | Usuario de la base de datos                  |
| `DB_PASSWORD`            | Sí          | —           | Contraseña de la base de datos               |
| `SERVER_PORT`            | No          | `8081`      | Puerto de la API                             |
| `SPRING_PROFILES_ACTIVE` | No          | —           | `dev` para desarrollo local                  |

## Comandos

En Linux, macOS y Git Bash se usa `./mvnw`. En Windows `./mvnw.cmd`.

Compilar y empaquetar sin pruebas:

```bash
./mvnw -B package -DskipTests
```

Ejecutar pruebas y validaciones de spotless, Checkstyle y PMD:

```bash
./mvnw verify
```

Aplicar el formato:

```bash
./mvnw spotless:apply
```

Ejecutar API:

```bash
./mvnw spring-boot:run
./mvnw spging-boot:run -Dspring-boot.run.profiles=dev # Con perfil dev
./mvnw.cmd spging-boot:run "-Dspring-boot.run.profiles=dev" # Windows
```

Construir imagen:

```bash
docker build -t oikonomia-api .
```

Levantar solo la base de datos:

```bash
docker compose up -d
```

Levantar base de datos y API

```bash
docker compose --profile app up -d --build
```

Ver los logs de la API:

```bash
docker compose logs -f api
```

Detener y borrar los datos:

```bash
docker compose --profile app down -v
```

## Frontend

![Captura de pantalla de la página de transacciones](docs/images/frontend-overview.png)

[Repositorio](https://github.com/JSamuelAP/oikonomia-ui) del cliente web. Construido con Angular 22, PrimeNG,
TailwindCSS y Signal Forms.

Esta API es compatible desde la versión __v1.0.0__ de la app.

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

[![email badge](https://img.shields.io/badge/email-EA4335?style=for-the-badge&logo=gmail&logoColor=white)](mailto:sp4619168@gmail.com)

## Licencia

El código fuente de este proyecto está licenciado bajo la licencia [MIT](https://choosealicense.com/licenses/mit/).

Todos los recursos visuales (logotipos, imágenes, capturas de pantalla, marca personal) NO están cubiertos por esta
licencia y no pueden reutilizarse sin permiso explícito.
