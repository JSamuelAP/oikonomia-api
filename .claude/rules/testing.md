---
paths:
  - "src/test/**"
---

# Tests

- Nombre del método: `should<Resultado>When<Condición>`, con un `@DisplayName` legible ("Should ... when ...").
- Agrupa por operación con clases `@Nested` (cada una con su `@DisplayName`) cuando una operación tenga varios
  tests; si la clase prueba una sola cosa, déjalos sueltos.
- `verify(mock, never())` usa el matcher más amplio (`verify(repo, never()).save(any())`): prueba que no hubo ninguna llamada.
- `verify(mock)` usa los argumentos más específicos posibles (`verify(repo).findAllByUser(userId, yearMonth)`).
- Para revisar el objeto que recibe un mock: `ArgumentCaptor` y
  `assertThat(captor.getValue()).usingRecursiveComparison().isEqualTo(expected)`.
- Tests de persistencia y de extremo a extremo: extienden `IntegrationTestSupport` (Testcontainers, PostgreSQL real),
  que vacía las tablas en cada `@BeforeEach`. No uses `@Transactional`: el rollback ocultaría los errores de
  `flush`, las restricciones y los índices. Si necesitas una transacción, usa `transactionTemplate`.
