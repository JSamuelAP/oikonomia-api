# Headers de respuesta para clientes en otro origen

Issue: #75

## Objetivo

Un front en otro origen no puede leer el `Location` de los `201`, no recibe el challenge que RFC 9110 exige en los
`401` y no sabe cuándo se recupera su cuota de rate limit hasta chocar con un `429`.

## Alcance

- Exponer `Location`, `WWW-Authenticate` y `RateLimit-Reset` en CORS (`Access-Control-Expose-Headers`).
- `WWW-Authenticate: Bearer` en todas las respuestas `401`.
- Header `RateLimit-Reset` en las respuestas de rutas con rate limit.
- Documentar `RateLimit-Reset` y `WWW-Authenticate` en OpenAPI, junto a `RateLimit-Limit` y `RateLimit-Remaining`.
- Documentar `Location` en OpenAPI en las respuestas `201` que lo envían (categorías, presupuestos, transacciones).

### Fuera de alcance

- `Location` absoluto: RFC 9110 admite URIs relativos.
- Parámetros de error de RFC 6750 (`error="invalid_token"`...) en `WWW-Authenticate`.
- Exponer `Content-Type` (ya es safelisted) o `Set-Cookie` (el navegador nunca lo expone).

## Comportamiento y casos borde

- `Location`: no cambia su valor; solo pasa a ser legible desde un origen permitido.
- `WWW-Authenticate: Bearer` en todo `401`, venga de un token ausente, inválido o expirado (filtro JWT), de un
  login con credenciales incorrectas o de un refresh token ausente o inválido. El cuerpo `ProblemDetail` no cambia.
- `RateLimit-Reset`: segundos enteros hasta que el bucket recupere toda su capacidad, redondeados hacia arriba.
  - Va en todas las respuestas que hoy llevan `RateLimit-Limit` (éxito, error y `429`).
  - En un `429` es mayor o igual que `Retry-After`.
  - No aparece en los preflight `OPTIONS`, en rutas fuera de `/api/**` ni con el rate limit desactivado.

## Criterios de aceptación

- [x] Cuando se crea un recurso desde un origen permitido, entonces la respuesta `201` incluye `Location` y
      `Access-Control-Expose-Headers` incluye `Location`.
- [x] Cuando una ruta con rate limit recibe una petición desde un origen permitido, entonces
      `Access-Control-Expose-Headers` incluye `RateLimit-Reset`, además de los ya expuestos.
- [x] Sin token, o con un token inválido, una ruta protegida responde `401` con `WWW-Authenticate: Bearer`.
- [x] Cuando una ruta protegida responde `401` a una petición desde un origen permitido, entonces
      `Access-Control-Expose-Headers` incluye `WWW-Authenticate`.
- [x] Un login con credenciales incorrectas y un refresh con token inválido responden `401` con
      `WWW-Authenticate: Bearer`.
- [x] Dada una ruta con rate limit, cuando la petición se acepta, entonces la respuesta incluye `RateLimit-Reset`
      con un entero positivo.
- [x] Cuando se agota el bucket, entonces el `429` incluye `RateLimit-Reset` mayor o igual que `Retry-After`.
- [x] Un preflight `OPTIONS` no incluye `RateLimit-Reset`.
- [x] La especificación OpenAPI documenta `RateLimit-Limit`, `RateLimit-Remaining` y `RateLimit-Reset` en todas las
      respuestas de las rutas con rate limit (éxito, error y `429`).
- [x] La especificación OpenAPI documenta `WWW-Authenticate` en las respuestas `401`.
- [x] La especificación OpenAPI documenta `Location` en el `201` de crear categoría, presupuesto y transacción.

## Contrato

### Endpoints

Sin endpoints nuevos.

### Headers

| Header                          | Dónde                              | Valor                                   |
|---------------------------------|------------------------------------|-----------------------------------------|
| `Access-Control-Expose-Headers` | Respuestas CORS de `/api/**`       | Añade `Location`, `WWW-Authenticate` y `RateLimit-Reset` |
| `WWW-Authenticate`              | Toda respuesta `401`               | `Bearer`                                |
| `RateLimit-Reset`               | Respuestas de rutas con rate limit | Segundos hasta el bucket lleno (entero) |
