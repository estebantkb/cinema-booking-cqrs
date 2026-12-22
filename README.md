# cinema-booking-cqrs

Aplicación de demostración de **CQRS** (separación de comandos y consultas) sobre una arquitectura hexagonal con DDD.

Simula la venta de entradas de **CineCentral**, una cadena de cines ficticia.

## Qué hace la aplicación

- Muestra la cartelera por ciudad, complejo y fecha.
- Permite elegir butacas y comprar entradas para una función.
- Permite ver las entradas compradas y cancelarlas.
- Permite calificar de 1 a 5 estrellas las películas que el cliente ya vio.
- Muestra el promedio de cada película y un ranking de las mejor calificadas.
- Impide que una misma butaca se venda dos veces.
- Incluye un laboratorio de sincronización para observar cómo el modelo de lectura alcanza al de escritura.

## Cómo funciona

Los comandos pasan por el dominio y se guardan en PostgreSQL. Las consultas se responden solo desde Redis, con vistas desnormalizadas.

```mermaid
flowchart LR
    Frontend -->|comandos| Domain[Command handlers y dominio]
    Domain --> PostgreSQL
    Domain -->|IMMEDIATE| Projectors[Proyectores]
    Domain -->|EVENTUAL| Kafka --> Projectors
    Projectors --> Redis
    PostgreSQL -->|jobs programados y rebuild| Redis
    Redis -->|consultas| Frontend
```

El modelo de lectura se sincroniza de cuatro formas:

| Estrategia | Cuándo se actualiza Redis | Disponibilidad |
|---|---|---|
| Inmediata | En el hilo de la petición, después del commit y antes de la respuesta | Modo `IMMEDIATE` (por defecto) |
| Eventual | Cuando el consumidor de Kafka recibe el evento | Modo `EVENTUAL` |
| Programada | El reporte de taquilla y el ranking de películas se recalculan cada 30 segundos | Siempre |
| Bajo demanda | Todas las vistas se reconstruyen desde PostgreSQL | Siempre |

No hay Outbox: si Kafka está caído en modo `EVENTUAL`, la compra o la calificación se guarda igual en PostgreSQL, el evento perdido se registra como error y un rebuild pone Redis al día.

## Decisiones de arquitectura

- [ADR 0001](docs/adr/0001-movie-rating-synchronization.md) (propuesta): cómo se sincronizaría en producción cada vista de calificaciones.

## Tecnologías

| Capa | Tecnología |
|---|---|
| Backend | Java 25, Spring Boot 4, Gradle |
| Modelo de escritura | PostgreSQL, Flyway |
| Modelo de lectura | Redis |
| Mensajería | Apache Kafka |
| Frontend | React, TypeScript, Vite, MUI |
| Pruebas | JUnit 5, AssertJ |
| Infraestructura local | Docker Compose |

## Cómo ejecutarla

Los comandos se ejecutan desde la raíz del repositorio y requieren Docker en marcha.

### Todo en Docker

```bash
docker compose --profile app up -d --build
```

### Backend y frontend en local

Requiere JDK 25 y Node.js. Levanta la infraestructura:

```bash
docker compose up -d
```

Inicia el backend:

```bash
cd back/cinema-booking-cqrs
./gradlew bootRun
```

Inicia el frontend en otra terminal:

```bash
cd front
npm install
npm run dev
```

### Direcciones

| Servicio | URL |
|---|---|
| Frontend | http://localhost:5173 |
| Backend | http://localhost:8080 |
| Redis Insight | http://localhost:5540 |
| Kafka UI | http://localhost:8085 |

## Cambiar el modo de sincronización

El modo se aplica a toda la aplicación, tanto a las compras como a las calificaciones. Define estas variables de entorno antes de iniciar el backend o Docker Compose:

| Variable | Valores | Por defecto |
|---|---|---|
| `CINEMA_SYNCHRONIZATION_MODE` | `IMMEDIATE`, `EVENTUAL` | `IMMEDIATE` |
| `CINEMA_SYNCHRONIZATION_EVENTUAL_ARTIFICIALDELAY` | Una duración, por ejemplo `3s` | `0ms` |

Por ejemplo, para levantar todo en modo `EVENTUAL` con un retraso de 10 segundos desde Bash:

```bash
export CINEMA_SYNCHRONIZATION_MODE=EVENTUAL
export CINEMA_SYNCHRONIZATION_EVENTUAL_ARTIFICIALDELAY=10s
docker compose --profile app up -d --build
```

Desde PowerShell:

```powershell
$env:CINEMA_SYNCHRONIZATION_MODE = "EVENTUAL"
$env:CINEMA_SYNCHRONIZATION_EVENTUAL_ARTIFICIALDELAY = "10s"
docker compose --profile app up -d --build
```

La barra superior muestra el modo activo. Para volver a los valores por defecto, abre una terminal nueva, donde las variables no están definidas, y ejecuta `docker compose --profile app up -d`.

Para ver la consistencia eventual con compras, usa `EVENTUAL` con un retraso de `3s`, compra butacas y compara enseguida PostgreSQL con Redis en la página **Laboratorio**. Las butacas que faltan en Redis aparecen resaltadas hasta que se consumen los eventos. Para verla con calificaciones, sigue [Cómo ver cada forma de sincronización](#cómo-ver-cada-forma-de-sincronización).

El esquema de la base de datos se simplificó después de los tags de las etapas. Si ejecutaste una versión anterior, recrea el volumen de PostgreSQL con `docker compose down -v` antes de volver a iniciar. Ese comando borra los datos locales.

## Cómo calificar una película

Un cliente puede calificar una película después de verla: necesita una compra confirmada para una función que ya empezó. Si vuelve a calificar la misma película, las estrellas nuevas reemplazan a las anteriores.

Las migraciones crean una función ya vista de cada película, con fecha del día anterior al primer arranque de la base, y una entrada confirmada para cada cliente. Por eso cualquier cliente puede calificar desde el inicio.

### Desde la web

1. Abre http://localhost:5173 y elige un cliente en la barra superior.
2. Entra a **Mis entradas** y pulsa **Calificar** en una entrada cuya función ya empezó.
3. Elige de 1 a 5 estrellas y pulsa **Enviar calificación**.
4. Abre **Cartelera** para ver el promedio de cada película en exhibición, o **Ranking** para ver las 10 mejor calificadas. Estas páginas no se refrescan solas: recárgalas para ver cambios posteriores.

### Desde la API

Busca un `screeningId` cuyo `startsAt` ya haya pasado y cuyo `status` sea `CONFIRMED`:

```bash
curl http://localhost:8080/api/customers/1/tickets
```

Envía la calificación con ese `screeningId`. En una base nueva, `1000` es una de las funciones ya vistas:

```bash
curl -X POST http://localhost:8080/api/movie-ratings \
  -H "Content-Type: application/json" \
  -d '{"screeningId": 1000, "customerId": 1, "stars": 5}'
```

La misma petición desde PowerShell:

```powershell
Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/movie-ratings `
  -ContentType "application/json" `
  -Body '{"screeningId": 1000, "customerId": 1, "stars": 5}'
```

La respuesta es `201` con el `movieRatingId`. Si la calificación se rechaza, la respuesta describe el problema e incluye la regla violada en `rule` cuando corresponde:

| Estado | Regla | Causa |
|---|---|---|
| 400 | | Falta un campo o tiene un formato inválido |
| 404 | | La función no existe |
| 409 | | El mismo cliente calificó la película dos veces a la vez |
| 422 | `ConfirmedPurchaseRequired` | El cliente no tiene una compra confirmada para la función |
| 422 | `ScreeningNotStarted` | La función todavía no empieza |
| 422 | `InvalidStarRating` | Las estrellas no están entre 1 y 5 |

## Cómo ver cada forma de sincronización

Sigue el log del backend mientras calificas una película:

```bash
docker compose logs -f --tail 0 --no-log-prefix backend
```

Si el backend corre en local, las mismas líneas aparecen en la terminal donde lo iniciaste.

### Inmediata

Con el modo por defecto, califica una película y abre **Cartelera**: el promedio nuevo ya aparece. La línea `SYNC` sale antes que la línea `HTTP` y en el mismo hilo, porque Redis se actualiza antes de responder:

```
13:01:09.582 [exec-1        ] [CMD  ] RateMovie customer=1 screening=1000 stars=4 postgres=19ms
13:01:09.584 [exec-1        ] [SYNC ] IMMEDIATE MovieRated projectors=1 redis=1ms lag=12ms
13:01:09.585 [exec-1        ] [HTTP ] POST /api/movie-ratings 201 total=23ms
```

### Eventual

Levanta la aplicación en modo `EVENTUAL` con un retraso de `10s`, como se explica en [Cambiar el modo de sincronización](#cambiar-el-modo-de-sincronización). Califica una película con estrellas que cambien su promedio y abre **Cartelera** enseguida: todavía muestra el promedio anterior. Recárgala cuando aparezca la línea `SYNC` para ver el nuevo.

Este ejemplo se tomó con un retraso de `3s`. La respuesta sale primero y el consumidor de Kafka actualiza Redis después, en su propio hilo:

```
13:01:10.277 [exec-2        ] [CMD  ] RateMovie customer=2 screening=1000 stars=1 postgres=368ms
13:01:10.466 [exec-2        ] [KAFKA] published MovieRated partition=0 offset=0
13:01:10.470 [exec-2        ] [HTTP ] POST /api/movie-ratings 201 total=611ms
13:01:13.538 [consumer-0    ] [SYNC ] EVENTUAL MovieRated projectors=1 redis=54ms lag=3286ms
```

El evento se puede revisar en Kafka UI, en el topic `cinema.ticketing.domain-events`.

### Programada

Dos jobs recalculan su vista desde PostgreSQL en ambos modos, sin que nadie lo pida. El intervalo de cada uno es un cron de `application.yaml`:

| Vista | Propiedad | Por defecto | Línea del log |
|---|---|---|---|
| Reporte de taquilla | `cinema.synchronization.box-office-report.cron` | `*/30 * * * * *` (cada 30 segundos) | `[JOB  ] BoxOfficeReport` |
| Ranking de películas | `cinema.synchronization.top-rated-movies.cron` | `*/30 * * * * *` (cada 30 segundos) | `[JOB  ] TopRatedMovies` |

El ranking también se actualiza con cada calificación. El job sirve para corregirlo si una actualización se perdió. Para verlo, califica la película 1 («El último faro de Andrómeda») y cambia a mano su puntaje en el ranking:

```bash
docker compose exec redis redis-cli ZADD cinema:top-rated-movies 1 1
```

**Ranking** muestra 1,0 para esa película. Espera la siguiente línea `TopRatedMovies` y recarga la página: vuelve el promedio correcto.

```
15:20:00.016 [scheduling-1  ] [JOB  ] TopRatedMovies movies=2 total=13ms
15:20:00.025 [scheduling-1  ] [JOB  ] BoxOfficeReport cinemaComplexes=3 screenings=24 total=7ms
```

El job no corrige el promedio de **Cartelera**. Ese se recupera con el rebuild o cuando alguien vuelve a calificar la película.

### Bajo demanda

Borra el resumen de calificaciones de una película para simular una actualización perdida:

```bash
docker compose exec redis redis-cli DEL cinema:movie-rating-summary:1
```

Esa película aparece ahora sin calificaciones. Pulsa **Reconstruir Redis** en **Laboratorio** o ejecuta el rebuild desde la API, y el promedio se recupera desde PostgreSQL:

```bash
curl -X POST http://localhost:8080/api/administration/read-models/rebuild
```

En PowerShell, usa `Invoke-RestMethod -Method Post -Uri` con la misma dirección.

### Experimentos

- [Lag de las calificaciones](experiments/rating-lag/README.md): lag y tiempo de respuesta de 20 calificaciones en cada modo.
- [Dato desactualizado](experiments/stale-rating/README.md): capturas de un promedio desactualizado en modo `EVENTUAL`.

## API

### Comandos

| Método | Ruta | Acción |
|---|---|---|
| POST | `/api/ticket-purchases` | Comprar entradas (`screeningId`, `customerId`, `seatCodes`) |
| DELETE | `/api/ticket-purchases/{ticketPurchaseId}` | Cancelar una compra |
| POST | `/api/movie-ratings` | Calificar una película o reemplazar su calificación (`screeningId`, `customerId`, `stars`) |

### Consultas

Leen solo de Redis.

| Método | Ruta | Vista |
|---|---|---|
| GET | `/api/cinema-complexes` | Complejos con su ciudad |
| GET | `/api/cinema-complexes/{cinemaComplexId}/showtimes?date=` | Cartelera de un día |
| GET | `/api/screenings/{screeningId}/seat-map` | Mapa de butacas |
| GET | `/api/customers/{customerId}/tickets` | Entradas de un cliente |
| GET | `/api/movies/{movieId}/rating` | Promedio y cantidad de calificaciones de una película |
| GET | `/api/top-rated-movies` | Las 10 películas con mejor promedio |
| GET | `/api/box-office-reports?date=` | Reporte de taquilla |

### Administración

| Método | Ruta | Acción |
|---|---|---|
| GET | `/api/administration/synchronization/status` | Modo activo, retraso artificial y cron del reporte |
| POST | `/api/administration/read-models/rebuild` | Reconstruir todas las vistas desde PostgreSQL |
| GET | `/api/administration/diagnostics/screenings/{screeningId}/consistency` | Comparar las butacas ocupadas en PostgreSQL y en Redis |

## Datos de las calificaciones

### PostgreSQL

La tabla `movie_rating` del esquema `cinema` guarda una fila por cliente y película, con las estrellas, la función a la que asistió y la fecha de la calificación.

### Claves de Redis

| Clave | Tipo | Contenido |
|---|---|---|
| `cinema:movie-ratings:{movieId}` | Hash | `customerId` → JSON con `stars` y `ratedAt` |
| `cinema:movie-rating-summary:{movieId}` | String (JSON) | `movieId`, `averageStars` y `ratingCount` |
| `cinema:top-rated-movies` | Sorted set | `movieId` con su promedio como puntaje |
| `cinema:movie-titles` | Hash | `movieId` → título; lo usa el ranking y solo lo escribe el rebuild |

Un script de Lua actualiza las tres primeras claves de forma atómica con cada calificación. Ignora una calificación más antigua que la guardada, y recibir dos veces el mismo evento deja el mismo resultado. Además, un job programado recalcula `cinema:top-rated-movies` desde PostgreSQL cada 30 segundos. Los valores se pueden ver en Redis Insight o con `redis-cli`:

```bash
docker compose exec redis redis-cli GET cinema:movie-rating-summary:1
docker compose exec redis redis-cli ZREVRANGE cinema:top-rated-movies 0 9 WITHSCORES
```

### Evento de dominio y clave de Kafka

Cada calificación nueva o reemplazada registra un evento `MovieRated` con `eventId`, `occurredAt`, `movieRatingId`, `movieId`, `customerId`, `screeningId` y `starRating`.

En modo `EVENTUAL` viaja por el topic `cinema.ticketing.domain-events`. La clave del mensaje es el `movieId`, para que las calificaciones de una misma película conserven su orden dentro de la misma partición. Los eventos de compra y cancelación usan el `screeningId`.

## Pruebas

Las pruebas de integración usan la infraestructura de Docker Compose, con su propio esquema de PostgreSQL, base de Redis y topic de Kafka:

```bash
docker compose up -d
cd back/cinema-booking-cqrs
./gradlew test
```

## Etapas

Cada etapa del proyecto tiene un tag de Git:

| Tag | Contenido |
|---|---|
| `stage-1-single-database` | Comandos y consultas separados sobre una sola base PostgreSQL |
| `stage-2-redis-immediate` | Modelos de lectura en Redis con sincronización inmediata |
| `stage-3-kafka-eventual` | Sincronización eventual con Kafka, reporte de taquilla y página de laboratorio |
