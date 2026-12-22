# CQ-14: experimento de lag con 20 calificaciones

El experimento envía 20 calificaciones seguidas (5 clientes por 4 películas) y mide dos cosas:

- **Lag**: tiempo entre que ocurre el evento `MovieRated` y que Redis queda actualizado. Es el `lag=` de las líneas `[SYNC]`.
- **Tiempo de respuesta**: lo que tarda el `POST /api/movie-ratings` en el servidor. Es el `total=` de las líneas `[HTTP]`.

## Resultados

Medición del 22 de diciembre de 2026, con 20 calificaciones por caso y tiempos en milisegundos.

| Modo | Retraso | Lag mínimo | Lag promedio | Lag máximo | Respuesta mínima | Respuesta promedio | Respuesta máxima |
|---|---|---|---|---|---|---|---|
| IMMEDIATE | 0 s | 5 | 6 | 13 | 13 | 15 | 26 |
| EVENTUAL | 0 s | 12 | 13 | 18 | 14 | 17 | 21 |
| EVENTUAL | 2 s | 2015 | 20809 | 39737 | 12 | 15 | 23 |
| EVENTUAL | 5 s | 5014 | 52300 | 99727 | 14 | 16 | 25 |

Lag según el orden en que se procesó cada evento:

| Evento procesado | 1 | 5 | 10 | 15 | 20 |
|---|---|---|---|---|---|
| EVENTUAL, 0 s | 13 | 12 | 12 | 12 | 12 |
| EVENTUAL, 2 s | 2015 | 9840 | 19617 | 29974 | 39737 |
| EVENTUAL, 5 s | 5014 | 24835 | 49596 | 74968 | 99727 |

Las líneas de log de las que salen estos números están en [`results`](results).

## Por qué el lag crece dentro de cada tanda

El consumidor de Kafka procesa los eventos **uno por uno**, en un solo hilo (`consumer-0` en los logs), y espera el retraso artificial **antes de cada evento**. Las 20 calificaciones llegan en menos de un segundo, mucho más rápido de lo que el consumidor puede atenderlas, así que se forma una cola.

El primer evento solo espera su propio retraso. El segundo espera el del primero más el suyo, y así hasta el último:

```
lag del evento n ≈ n × retraso − tiempo transcurrido entre el primer envío y el envío de ese evento
```

- Con 2 s, el último evento debería tardar cerca de 20 × 2 = 40 s. Se midieron 39,7 s.
- Con 5 s, cerca de 20 × 5 = 100 s. Se midieron 99,7 s.
- El promedio queda cerca de la mitad del máximo porque el lag crece de forma casi lineal.
- Con 0 s no hay cola: cada evento se proyecta antes de que llegue el siguiente y el lag se mantiene entre 12 y 18 ms.

El crecimiento no viene de Redis, que tarda pocos milisegundos por evento. Viene de que los eventos llegan más rápido de lo que se consumen.

El topic tiene 3 particiones, pero eso no evita la cola: un único hilo las atiende todas. Kafka solo garantiza el orden dentro de cada partición, por lo que el orden de proceso puede variar un poco respecto al de envío.

## Qué muestra la comparación

- **El retraso no afecta a quien califica.** La respuesta promedio se mantiene entre 15 y 17 ms aunque el lag llegue a casi 100 s, porque la petición termina al publicar el evento y no espera al consumidor.
- **El costo aparece en la lectura.** Durante esos segundos, la cartelera y el ranking muestran datos anteriores.
- **En modo inmediato el lag es mínimo** (6 ms en promedio) porque Redis se actualiza en el mismo hilo de la petición, antes de responder.
- **El modo eventual no respondió más rápido que el inmediato.** Proyectar una calificación cuesta muy poco, y publicar en Kafka también toma tiempo. Las diferencias de 1 o 2 ms entre casos son demasiado pequeñas para sacar conclusiones. El modo eventual convendría más si la proyección fuera lenta.

## Condiciones de la medición

- Todo corrió en una misma máquina Linux de 4 núcleos, en contenedores, con Java 25, PostgreSQL 18.7, Redis 8.12.2 y Kafka 4.4.0. PostgreSQL, Redis y Java se instalaron desde conda-forge, no desde las imágenes oficiales del `compose.yaml`.
- Antes de cada caso se envían 5 calificaciones de calentamiento, que no se cuentan, para no medir el arranque de Java ni la conexión inicial a Kafka.
- Las 20 calificaciones ya existían, así que en todos los casos se midió el reemplazo de una calificación. En una base nueva, el primer caso también crea calificaciones.
- Es una sola tanda por caso. En otra computadora los tiempos de respuesta cambiarán, pero el crecimiento del lag debe ser el mismo.

## Cómo repetirlo

Requiere Docker y Bash (en Windows, Git Bash). Desde la raíz del repositorio, con el puerto 8080 libre:

```bash
bash experiments/rating-lag/measure-rating-lag.sh
```

Tarda unos 4 minutos, más la construcción de la imagen la primera vez. El script levanta el backend una vez por caso, reemplaza los archivos de `results`, deja la tabla en `results/summary.md` y al terminar detiene el backend. Las 20 calificaciones quedan guardadas con 4 estrellas en la base local. Las tablas de este documento no se actualizan solas.
