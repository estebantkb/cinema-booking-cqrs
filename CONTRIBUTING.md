# Cómo trabajamos

## Ramas

```
feature/CQ-<n>-<nombre> → dev → test → main
```

- `feature/CQ-<n>-<nombre>`: una rama por tarea de Jira, creada desde `dev`.
- `dev`: integración del equipo.
- `test`: versión completa donde se corren los experimentos y se toma la evidencia.
- `main`: lo que se entrega, con el tag `homework-movie-ratings`.

Un error se corrige en una rama `fix/CQ-<n>-<nombre>` desde `dev` y recorre el mismo camino.

```bash
git fetch origin
git switch -c feature/CQ-8-rating-projector --no-track origin/dev
```

## Commits

Formato: `<tipo>(<parte>): CQ-<n> <descripción en inglés>`

La clave `CQ-<n>` en la rama, los commits y el título del PR enlaza el trabajo con Jira.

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
3. Abrir el PR hacia `dev` de este repositorio, no hacia el repositorio original.
4. Esperar los checks `commits`, `backend` y `frontend` y la aprobación de otra persona del equipo.
5. Unir con merge commit. La rama se borra sola.
