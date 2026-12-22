# ADR 0001: sincronización en producción de las vistas de calificaciones

- **Estado:** propuesta, pendiente de que la confirmen los 4 integrantes
- **Fecha:** 22 de diciembre de 2026
- **Tarea:** CQ-20

## Contexto

Las calificaciones se guardan en PostgreSQL y se consultan desde tres vistas en Redis. Hay que elegir cómo se actualizaría cada una en producción: inmediata, eventual (Kafka), programada o bajo demanda.

Hoy un solo script de Redis actualiza las tres vistas juntas con cada evento `MovieRated`, y el modo inmediato o eventual se elige para toda la aplicación.

### Números que usamos

| Medición | Resultado | Origen |
|---|---|---|
| Lectura promedio de las calificaciones de una película, 10 000 lecturas | PostgreSQL 0,138 ms; Redis 0,025 ms | CQ-11 |
| Inmediato: lag promedio y máximo | 6 ms y 13 ms | [CQ-14](../../experiments/rating-lag/README.md) |
| Inmediato: respuesta promedio al calificar | 15 ms | CQ-14 |
| Eventual sin retraso: lag promedio y máximo | 13 ms y 18 ms | CQ-14 |
| Eventual sin retraso: respuesta promedio al calificar | 17 ms | CQ-14 |
| Eventual con 2 s de retraso artificial por evento: lag máximo tras 20 calificaciones | 39,7 s | CQ-14 |

## Decisión

| Vista | Método | Motivo en una línea | Desventaja aceptada |
|---|---|---|---|
| Calificaciones por película | Inmediata | Es la base del promedio y actualizarla no hizo más lenta la petición | Calificar depende de que Redis responda |
| Resumen | Inmediata | Quien califica espera ver su voto en el promedio | Si Redis falla, el promedio queda sin esa calificación hasta corregirlo |
| Ranking | Programada, cada 30 s | Tolera un atraso corto y se corrige solo desde PostgreSQL | Puede tardar unos 30 s en cambiar |

El **rebuild bajo demanda** queda como respaldo de las tres vistas, no como método principal: alguien tiene que ejecutarlo.

### 1. Calificaciones por película: inmediata

**Qué es la vista.** La clave `cinema:movie-ratings:{movieId}` guarda, por cada película, las estrellas que dio cada cliente y cuándo las dio. Si un cliente califica otra vez, su valor anterior se reemplaza. La web no la muestra directamente: sirve para calcular el promedio y la cantidad.

**Cómo se sincroniza.** Al calificar ocurre esto, todo dentro de la misma petición:

1. PostgreSQL guarda la calificación y confirma la transacción.
2. El mismo hilo entrega el evento `MovieRated` al proyector.
3. El proyector actualiza Redis.
4. El servidor responde al cliente.

**Motivo.**

- **Es la base del resumen.** El promedio se calcula con estos datos. Si estuvieran atrasados, el promedio también lo estaría.
- **Hacerlo antes de responder no costó tiempo apreciable.** En CQ-14, calificar tardó 15 ms en promedio en modo inmediato y 17 ms en eventual. Escribir en Redis tomó entre 1 y 3 ms de ese tiempo.
- **No exige operar Kafka** para una actualización tan corta.

**Desventaja aceptada.** La petición depende de Redis. Si Redis no responde, el cliente puede esperar unos 2 s, que es el tiempo límite configurado. La calificación no se pierde, porque ya está en PostgreSQL y la respuesta sigue siendo exitosa. Lo aceptamos porque el modo eventual tiene un riesgo parecido: si Kafka no responde, la petición también puede esperar unos 2 s.

### 2. Resumen: inmediata

**Qué es la vista.** La clave `cinema:movie-rating-summary:{movieId}` guarda el promedio de estrellas y la cantidad de calificaciones de una película. Es lo que se ve en cada película de la cartelera.

**Cómo se sincroniza.** Se actualiza en el mismo paso que las calificaciones por película. El script de Redis guarda la calificación, vuelve a calcular el promedio con todas las de esa película y escribe el resumen, todo de una sola vez. Así, el resumen nunca queda a medias respecto a las calificaciones de las que sale.

**Motivo.**

- **Quien califica espera ver su voto.** En modo inmediato, Redis ya está actualizado cuando llega la respuesta: el lag fue de 6 ms en promedio y 13 ms como máximo (CQ-14). Si el cliente abre la cartelera después, ve el promedio nuevo.
- **En eventual podría ver el promedio anterior.** Sin retraso el lag también fue bajo, 13 ms en promedio, pero nada garantiza que se mantenga si los eventos se acumulan. En [CQ-18](../../experiments/stale-rating/README.md), con un retraso artificial de 10 s, la cartelera siguió mostrando 5,0 después de recibir una calificación de 1 estrella.
- **Se lee mucho.** La cartelera pide un resumen por cada película. Leer de Redis tardó 0,025 ms y de PostgreSQL 0,138 ms, unas 5,5 veces más (CQ-11). Por eso conviene tener el resultado listo en Redis.

**Desventaja aceptada.** Si Redis falla justo al calificar, la calificación queda en PostgreSQL, pero el promedio no la incluye. El sistema no lo reintenta: solo escribe un `ERROR` en el log. Se corrige cuando ese cliente vuelve a calificar la película o cuando alguien ejecuta el rebuild. Lo aceptamos porque el dato original está a salvo y un promedio incompleto no impide comprar entradas.

### 3. Ranking: programada, cada 30 s

**Qué es la vista.** La clave `cinema:top-rated-movies` ordena las películas por promedio. La página «Ranking» muestra las 10 primeras.

**Cómo se sincroniza.** El job `TopRatedMoviesScheduledJob` (CQ-13) se ejecuta cada 30 s: calcula en PostgreSQL el promedio de todas las películas y reemplaza el ranking en Redis. No depende de que alguien califique ni de que llegue un evento. Las visitas leen solo de Redis. El intervalo se configura con `cinema.synchronization.top-rated-movies.cron`.

**Motivo.**

- **Tolera un atraso corto.** Quien abre el ranking quiere comparar películas, no comprobar si su voto ya se contó.
- **Se corrige solo.** Cada ejecución parte de los datos de PostgreSQL. Si una actualización anterior se perdió, el siguiente cálculo la incluye sin que nadie intervenga.
- **Su atraso tiene un límite conocido.** Es de unos 30 s más lo que tarde el job, lleguen 20 calificaciones o 2000. En eventual, el atraso depende de la cola: en CQ-14, con 2 s de retraso artificial, la última de 20 calificaciones tardó 39,7 s en verse.
- **PostgreSQL se consulta una vez por ejecución, no una vez por visita.** Las visitas usan Redis, el origen más rápido en CQ-11.

**Desventaja aceptada.** El ranking puede tardar unos 30 s en cambiar. Durante ese tiempo puede no coincidir con la cartelera: una película puede mostrar 4,2 en la cartelera y seguir con 5,0 en el ranking. Además, el job trabaja aunque no haya calificaciones nuevas. Lo aceptamos porque la diferencia dura poco y el intervalo se puede cambiar por configuración.

## Por qué no eventual

Kafka separa la petición de la proyección, pero aquí esa ventaja no se nota: Redis tardó entre 1 y 3 ms por calificación en modo inmediato (CQ-14). A cambio habría que operar un servicio más. Además, sin Outbox ni reintentos, un evento también puede perderse.

Convendría cambiar a eventual si la proyección se volviera lenta, si otro servicio necesitara `MovieRated` o si calificar no debiera esperar a Redis.

## Consecuencias

- Las calificaciones y el resumen no necesitan cambios: `IMMEDIATE` es el modo por defecto.
- El ranking necesita el job programado de CQ-13, que todavía no está en `dev`.
- Mientras el script siga escribiendo el ranking con cada evento, el job solo servirá para corregirlo. Para que sea su único origen hay que quitar esa escritura del script y hacer que el rebuild también recalcule el ranking.

## Límites de las mediciones

- CQ-14 es una sola tanda de 20 calificaciones por caso, en una sola máquina y sin carga real. La diferencia de 2 ms entre inmediato y eventual es muy pequeña: muestra que inmediato no fue más lento, no que sea más rápido.
- El lag de 39,7 s viene de un retraso artificial. Sirve para mostrar qué pasa cuando los eventos llegan más rápido de lo que se procesan, no como tiempo esperado en producción.
- Los 30 s del ranking son una propuesta, igual al cron del reporte de taquilla. No se midieron.
