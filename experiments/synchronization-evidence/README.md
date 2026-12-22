# CQ-15: evidencia de sincronización eventual, programada y caída de Kafka

Tres pruebas sobre las vistas de calificaciones en Redis. Las horas son de Ecuador (`America/Guayaquil`), del 22 de diciembre de 2026.

La película 1 es «El último faro de Andrómeda».

## 1. Sincronización eventual

Un cliente califica la película 1 con 5 estrellas. El consumidor tiene un retraso artificial de 3 s.

| Hora | Qué ocurre | Línea en la consola |
|---|---|---|
| 13:55:32.448 | La calificación queda guardada en PostgreSQL | `[CMD  ] RateMovie` |
| 13:55:32.618 | El evento se publica en Kafka | `[KAFKA] published MovieRated partition=0 offset=0` |
| 13:55:32.641 | El servidor responde al cliente | `[HTTP ] POST /api/movie-ratings 201` |
| 13:55:35.739 | El consumidor actualiza Redis | `[SYNC ] EVENTUAL MovieRated lag=3371ms` |

La respuesta sale en el hilo `exec-1` y Redis se actualiza unos 3 s después en otro hilo, `consumer-0`.

![Consola con las líneas CMD, KAFKA, HTTP y SYNC de una calificación](captures/1-eventual-console.png)

El mismo mensaje en Kafka UI: partición 0, offset 0 y clave `1`, que es el id de la película.

![Kafka UI con el mensaje del topic, su clave, partición y hora](captures/2-eventual-kafka-ui.png)

**Por qué la clave es el id de la película.** Kafka envía los mensajes con la misma clave a la misma partición y solo garantiza el orden dentro de cada partición. Así, las calificaciones de una película se procesan en el orden en que se publicaron.

## 2. Sincronización programada

El ranking se altera a mano en Redis y el job de CQ-13 lo corrige con los datos de PostgreSQL.

| Hora | Qué ocurre | Ranking (película: promedio) |
|---|---|---|
| 14:03:23.411 | Ranking correcto | 1: 5, 2: 3 |
| 14:03:23.960 | Ranking alterado con `ZADD` | 2: 3, 1: **1** |
| 14:03:30.022 | Se ejecuta el job: `[JOB  ] TopRatedMovies movies=2 total=6ms` | |
| 14:03:56.217 | Ranking corregido | 1: 5, 2: 3 |

Entre la alteración y la corrección no llegó ninguna calificación, así que el cambio viene del job.

![Consola con el job a la izquierda y los tres estados del ranking a la derecha](captures/3-scheduled-ranking.png)

## 3. Caída de Kafka

### Kafka detenido

Con el contenedor de Kafka detenido, dos clientes más califican la película 1 con 1 estrella. La captura muestra la calificación del cliente 3.

| Hora | Qué ocurre | PostgreSQL | Redis |
|---|---|---|---|
| 14:22:22.121 | La calificación se guarda: `[CMD  ] RateMovie` | | |
| 14:22:24.123 | El evento se pierde: `[KAFKA] ERROR lost MovieRated` | | |
| 14:22:24.125 | El cliente recibe `201` | | |
| 14:22:25.138 | Se comparan los datos | 2,3 (3 calificaciones) | **5 (1 calificación): desactualizado** |

La petición tardó 2038 ms porque la aplicación espera a Kafka hasta 2 s antes de darlo por caído.

![Consola con el evento perdido y la diferencia entre PostgreSQL y Redis](captures/4-kafka-down-console.png)

La cartelera lee de Redis, por lo que sigue mostrando 5,0 con 1 calificación.

![Cartelera con el promedio desactualizado](captures/5-kafka-down-web.png)

### Consistencia recuperada

El evento perdido nunca llegó a Kafka, así que encenderlo de nuevo no lo recupera. Se ejecuta `POST /api/administration/read-models/rebuild`, que reconstruye Redis desde PostgreSQL.

| Hora | Qué ocurre | PostgreSQL | Redis |
|---|---|---|---|
| 14:23:06.800 | Rebuild: `[JOB  ] ReadModelRebuild keys=130 total=182ms` | | |
| 14:27:07.234 | Se comparan los datos | 2,3 (3 calificaciones) | 2,33 (3 calificaciones): **iguales** |

El valor es correcto: (5 + 1 + 1) / 3 = 2,33.

![Consola con el rebuild y los datos iguales en PostgreSQL y Redis](captures/6-kafka-recovery-console.png)

La cartelera ya muestra 2,3 con 3 calificaciones.

![Cartelera con el promedio corregido](captures/7-kafka-recovery-web.png)

## Párrafo para el informe

> En modo eventual, el servidor confirmó una calificación a las 13:55:32.641 y Redis se actualizó a las 13:55:35.739, en el hilo del consumidor y con un lag de 3371 ms, de los cuales 3 s son un retraso artificial. La clave del mensaje es el id de la película, para conservar el orden de sus calificaciones. En la sincronización programada alteramos el ranking a mano y el job lo corrigió en su siguiente ejecución, unos 6 s después, a partir de PostgreSQL. Por último, detuvimos Kafka: las calificaciones se aceptaron con 201 y quedaron en PostgreSQL (promedio 2,3 con 3 calificaciones), pero los eventos se perdieron y Redis siguió en 5 con 1 calificación. El rebuild bajo demanda reconstruyó 130 claves en 182 ms y ambos volvieron a coincidir. PostgreSQL es la fuente de verdad: Redis puede desactualizarse, pero siempre se puede reconstruir.

## Condiciones de la prueba

- El backend corrió en Windows 11 con `gradlew bootRun`, Java 25 y el código de la rama `feature/CQ-13-ranking-job`. PostgreSQL, Redis y Kafka corrieron en Docker Desktop con las imágenes del `compose.yaml`.
- La calificación de la primera prueba tardó 1603 ms porque fue la primera petición tras arrancar la aplicación. Los tiempos de respuesta normales están en [CQ-14](../rating-lag/README.md).
- El cliente 3 envió la misma calificación varias veces para tomar la captura. Volver a calificar reemplaza la anterior, por eso la cantidad se mantiene en 3.
- Las líneas `WARN NetworkClient` son los intentos de reconexión mientras Kafka estaba detenido.
