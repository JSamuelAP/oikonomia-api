---
paths:
  - "**/infrastructure/out/persistence/**"
  - "src/main/resources/db/migration/**"
---

# Persistencia

- Las entidades JPA implementan `Persistable<UUID>` con un `@Transient isNewEntity = true` que `@PostLoad` y
  `@PostPersist` ponen en `false`. Copia el patrón de `CategoryJpaEntity`.
- Borrado lógico con `deleted_at`. La unicidad se garantiza con índices únicos parciales
  (`CREATE UNIQUE INDEX ... WHERE deleted_at IS NULL`), nunca con `UNIQUE` en la columna: así se puede recrear un
  registro borrado.
- Toda búsqueda de un registro filtra por `(id, userId)` y `deletedAt IS NULL`
  (p. ej. `findByIdAndUserIdAndDeletedAtIsNull`). Nunca solo por `id`.
- Consultas por mes: rango semiabierto `fecha >= inicioDeMes AND fecha < inicioDelMesSiguiente`, sin funciones sobre
  `transaction_date` (ver `AGENTS.md`).
- Montos en `numeric(12, 2)` con `CHECK (monto > 0)`; en Java, `BigDecimal`.
- El esquema cambia solo con una migración Flyway nueva (`V<n>__descripcion.sql`); nunca edites una ya aplicada.
