# cinema-booking-cqrs

A demo application showcasing **CQRS** (Command Query Responsibility Segregation) on top of a hexagonal architecture with DDD.

It simulates ticket sales for **CineCentral**, a fictional cinema chain.

## What the app does

- Shows the movie listings by city, cinema complex and date.
- Lets customers pick seats and buy tickets for a screening.
- Lets customers view their purchased tickets and cancel them.
- Prevents the same seat from being sold twice.
- Includes a synchronization laboratory to watch how the read model catches up with the write model.

## How it works

Commands go through the domain and are stored in PostgreSQL. Queries are served only from Redis, using denormalized views.

```mermaid
flowchart LR
    Frontend -->|commands| Domain[Command handlers and domain]
    Domain --> PostgreSQL
    Domain -->|IMMEDIATE| Projectors
    Domain -->|EVENTUAL| Kafka --> Projectors
    Projectors --> Redis
    PostgreSQL -->|scheduled report and rebuild| Redis
    Redis -->|queries| Frontend
```

The read model is synchronized in four ways:

| Strategy | When Redis is updated | Availability |
|---|---|---|
| Immediate | In the request thread, after the commit and before the response | `IMMEDIATE` mode (default) |
| Eventual | When the Kafka consumer receives the event | `EVENTUAL` mode |
| Scheduled | The box office report is recalculated every 30 seconds | Always |
| On demand | Every view is rebuilt from PostgreSQL | Always |

There is no Outbox: if Kafka is down in `EVENTUAL` mode, the purchase is still confirmed, the lost event is logged as an error, and a rebuild brings Redis up to date.

## Architecture decisions

- [ADR 0001](docs/adr/0001-movie-rating-synchronization.md) (in Spanish, proposed): how each movie rating view would be synchronized in production.

## Tech stack

| Layer | Technology |
|---|---|
| Backend | Java 25, Spring Boot 4, Gradle |
| Write model | PostgreSQL, Flyway |
| Read model | Redis |
| Messaging | Apache Kafka |
| Frontend | React, TypeScript, Vite, MUI |
| Tests | JUnit 5, AssertJ |
| Local infrastructure | Docker Compose |

## Running it

### Everything in Docker

```bash
docker compose --profile app up -d --build
```

### Backend and frontend locally

Requires JDK 25 and Node.js. Start the infrastructure from the repository root:

```bash
docker compose up -d
```

Start the backend:

```bash
cd back/cinema-booking-cqrs
./gradlew bootRun
```

Start the frontend in another terminal:

```bash
cd front
npm install
npm run dev
```

### URLs

| Service | URL |
|---|---|
| Frontend | http://localhost:5173 |
| Backend | http://localhost:8080 |
| Redis Insight | http://localhost:5540 |
| Kafka UI | http://localhost:8085 |

## Switching the synchronization mode

Set these environment variables before starting the backend or Docker Compose:

| Variable | Values | Default |
|---|---|---|
| `CINEMA_SYNCHRONIZATION_MODE` | `IMMEDIATE`, `EVENTUAL` | `IMMEDIATE` |
| `CINEMA_SYNCHRONIZATION_EVENTUAL_ARTIFICIALDELAY` | A duration such as `3s` | `0ms` |

To see eventual consistency in action, use `EVENTUAL` with a `3s` delay, buy some seats and compare PostgreSQL with Redis right away in the laboratory page. The seats missing in Redis are highlighted until the events are consumed.

The database schema was simplified after the stage tags. If you ran an earlier version, recreate the PostgreSQL volume with `docker compose down -v` before starting again.

## Tests

The integration tests use the Docker Compose infrastructure, with their own PostgreSQL schema, Redis database and Kafka topic:

```bash
docker compose up -d
cd back/cinema-booking-cqrs
./gradlew test
```

## Stages

Each stage of the project has a Git tag:

| Tag | Content |
|---|---|
| `stage-1-single-database` | Commands and queries separated over a single PostgreSQL database |
| `stage-2-redis-immediate` | Redis read models with immediate synchronization |
| `stage-3-kafka-eventual` | Eventual synchronization with Kafka, box office report and laboratory page |
