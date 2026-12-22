# Cómo trabajamos

## Ramas

- `master`: lo que se entrega. Solo recibe PR desde `develop`.
- `develop`: integración del equipo.
- `feature/<nombre>`: una rama por tarea, creada desde `develop`.

```bash
git fetch origin
git switch -c feature/rating-read-model --no-track origin/develop
```

## Commits

Formato: `<tipo>(<parte>): <descripción en inglés>`

- Tipos: `feat`, `fix`, `refactor`, `test`, `docs`, `build`, `chore`.
- Partes: `back`, `front`, `infra`. La parte se omite en `docs`.
- Un commit contiene una sola idea y compila por sí solo.

## Código

- Seguir las convenciones del repositorio: nombres completos en inglés, sin comentarios, sin Lombok.
- Archivos nuevos de 100 líneas como máximo.
- Sin APIs obsoletas, imports sin usar ni código muerto.

## Pull requests

1. Probar en local: `./gradlew build` en el backend; `npm run lint` y `npm run build` en el frontend.
2. Subir la rama con `git push -u origin <rama>`.
3. Abrir el PR hacia `develop` de este repositorio, no hacia el repositorio original.
4. Esperar los checks `backend` y `frontend` y la revisión de otra persona del equipo.
