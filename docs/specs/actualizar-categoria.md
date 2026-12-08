# Actualizar categoría

Issue: #5

## Objetivo

El usuario no puede corregir el nombre de una categoría: hoy tendría que borrarla y crear otra, perdiendo el vínculo
con sus transacciones y presupuestos. Este endpoint permite renombrarla conservando su id.

## Alcance

- `PUT /api/v1/categories/{id}` para cambiar el nombre de una categoría activa del usuario autenticado.

### Fuera de alcance

- Cambiar el `flowType`: el balance mensual clasifica las transacciones por el tipo de su categoría, y cambiarlo
  reclasificaría todo el historial. Para cambiar de tipo, se crea otra categoría.
- Restaurar o editar categorías eliminadas.
- `PATCH`.

## Comportamiento y casos borde

- Caso normal: se actualiza el nombre y se responde `204` sin cuerpo. El id y el `flowType` no cambian.
- El nombre se recorta (`trim`) antes de validar, igual que en la creación; mismas reglas: obligatorio, 2–50
  caracteres.
- Nombre duplicado: si ya existe otra categoría activa del usuario con ese nombre y el mismo `flowType`, `409`.
- Mismo nombre que el actual: no es conflicto (la comprobación de duplicados excluye la propia categoría); `204`.
- Una categoría eliminada con ese nombre no cuenta como duplicado (el índice único solo cubre las activas).
- Categoría inexistente, de otro usuario o eliminada: `404` (no se revela si existe).
- Si el body trae `flowType` u otros campos, se ignoran.
- Las vistas de otros módulos (budgets, transacciones) muestran el nombre nuevo, porque lo piden por id.

## Criterios de aceptación

- [x] Dada una categoría activa propia, cuando hago PUT con un nombre válido, entonces responde `204` y un GET
      posterior devuelve el nombre nuevo con el mismo `flowType`.
- [x] Dada otra categoría activa propia con nombre "Comida" y el mismo `flowType`, cuando renombro a "Comida",
      entonces responde `409`.
- [x] Dada una categoría de otro `flowType` llamada "Comida", cuando renombro a "Comida", entonces responde `204`.
- [x] Cuando hago PUT con el nombre que ya tiene la categoría, entonces responde `204`.
- [x] Dada una categoría eliminada con nombre "Comida", cuando renombro otra a "Comida", entonces responde `204`.
- [x] Cuando el nombre está vacío, solo tiene espacios, tiene 1 carácter o más de 50, entonces responde `400`.
- [x] Cuando el id no existe, es de otro usuario o la categoría está eliminada, entonces responde `404`.
- [x] Sin token, responde `401`.

## Contrato

### Endpoints

| Método | Ruta                      | Respuesta | Errores                    |
|--------|---------------------------|-----------|----------------------------|
| `PUT`  | `/api/v1/categories/{id}` | `204`     | `400`, `401`, `404`, `409` |

### DTOs

`UpdateCategoryRequest` (separado de `CreateCategoryRequest`, aunque hoy compartan el campo `name`):

| Campo  | Tipo     | Validación                                          |
|--------|----------|-----------------------------------------------------|
| `name` | `string` | Obligatorio, se recorta con `trim`, 2–50 caracteres |

Respuesta: sin cuerpo.
