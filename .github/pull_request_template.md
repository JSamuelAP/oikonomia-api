<!--
El título del PR se convierte en el commit de `main` (squash): usa Conventional Commits (feat:, fix:, refactor:,
test:, docs:, ci:, chore:...).
Quita las secciones que no apliquen.
-->

## Resumen

<!-- ¿Qué cambia y por qué? Una o dos frases. -->

## Issue relacionado

Closes #

## Spec

<!-- Solo si es una feature. -->

`docs/specs/...`

## Cambios

<!--
- Módulo o componente afectado y qué hace distinto
- Decisiones de diseño y su porqué (en especial, alternativas descartadas)
- Cambios incompatibles o acciones requeridas (variables de entorno, migraciones, versiones de la API)
- Lo que se dejó fuera a propósito
- NO nombres de archivo ni números de línea
-->

## Cómo probar

<!-- Pasos o comandos para verificar el cambio. -->

## Checklist

- [ ] El título sigue Conventional Commits
- [ ] Revisé mi propio diff en _Files changed_
- [ ] Actualicé el README o la documentación, si aplica
- [ ] No incluyo secretos ni credenciales
- [ ] Agregué o actualicé tests
- [ ] `./mvnw verify` pasa en local
- [ ] Si cambia el esquema de la BD, incluí la migración
- [ ] Si cambia un endpoint o su contrato, lo reflejé en la documentación y comuniqué el impacto al frontend
