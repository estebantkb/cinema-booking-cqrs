# CQ-18: evidencia de dato desactualizado en la web

En modo eventual, la web muestra durante unos segundos el promedio anterior de una película aunque la nueva calificación ya esté guardada. Esta evidencia lo muestra con un retraso artificial de 10 s.

Cada captura incluye el navegador y la consola del backend en el mismo instante. Las horas son de Ecuador (`America/Guayaquil`), del 22 de diciembre de 2026.

## Línea de tiempo

Valentina Andrade califica con 1 estrella «El último faro de Andrómeda», que tenía cuatro calificaciones de 5 estrellas.

| Hora | Qué ocurre | Línea en la consola | Promedio en la web |
|---|---|---|---|
| 12:06:53.899 | Se abre la cartelera antes de calificar | `[QRY  ] MovieRating` | 5,0 (4 calificaciones) |
| 12:06:55.432 | La calificación queda guardada en PostgreSQL | `[CMD  ] RateMovie` | |
| 12:06:55.437 | El evento se publica en Kafka | `[KAFKA] published MovieRated` | |
| 12:06:55.438 | El servidor confirma la calificación, en 25 ms | `[HTTP ] POST /api/movie-ratings 201` | |
| 12:06:56.141 | Se vuelve a abrir la cartelera | `[QRY  ] MovieRating` | **5,0 (4 calificaciones): desactualizado** |
| 12:07:05.443 | El consumidor actualiza Redis | `[SYNC ] EVENTUAL MovieRated lag=10016ms` | |
| 12:07:08.298 | Se recarga la cartelera | `[QRY  ] MovieRating` | **4,2 (5 calificaciones): actualizado** |

El valor nuevo es correcto: (5 + 5 + 5 + 5 + 1) / 5 = 4,2.

Las líneas completas están en [`console.txt`](console.txt).

## Capturas

### 1. Antes de calificar

![Cartelera con promedio 5,0 y 4 calificaciones](captures/1-before-rating.png)

### 2. Calificación enviada

![Mis entradas con el aviso de calificación enviada](captures/2-rating-sent.png)

### 3. Promedio anterior, justo después de calificar

La consola ya muestra `RateMovie` y el `201`, pero todavía no hay ninguna línea `SYNC`.

![Cartelera que todavía muestra 5,0 y 4 calificaciones](captures/3-stale-average.png)

### 4. Promedio nuevo, después del retraso

La lectura es posterior a la línea `SYNC`.

![Cartelera con promedio 4,2 y 5 calificaciones](captures/4-updated-average.png)

## Párrafo para el informe

> En modo eventual, la escritura y la lectura no se actualizan al mismo tiempo. Para comprobarlo configuramos un retraso artificial de 10 segundos y calificamos con 1 estrella una película que tenía un promedio de 5,0 con cuatro calificaciones. PostgreSQL guardó la calificación a las 12:06:55.432 y el servidor confirmó la petición en 25 ms. Sin embargo, al abrir la cartelera a las 12:06:56.141, el promedio seguía siendo 5,0 con cuatro calificaciones, porque las consultas leen solo de Redis y el evento `MovieRated` aún no se había proyectado. El consumidor de Kafka actualizó Redis a las 12:07:05.443, con un lag de 10 016 ms, y la siguiente lectura, a las 12:07:08.298, ya mostró 4,2 con cinco calificaciones. El dato no se perdió ni era incorrecto en la fuente de verdad: el modelo de lectura estuvo desactualizado unos 10 segundos y luego convergió. Ese es el costo de la consistencia eventual: quien califica no espera a la proyección, pero durante ese intervalo puede ver un promedio que todavía no incluye su propia calificación.

## Condiciones de la prueba

- La aplicación corrió en un contenedor Linux en la nube, no en la computadora de un integrante, con PostgreSQL 18, Redis 8.12 y Kafka 4.4.0 en las imágenes del `compose.yaml`.
- Los clics y las capturas se hicieron con un navegador Chromium automatizado sobre la web real. Las capturas solo se recortaron para quitar el espacio vacío de la consola.
- Las cuatro calificaciones previas de 5 estrellas se enviaron antes por la API. Hubo un ensayo previo: su calificación se borró de PostgreSQL y Redis se reconstruyó antes de la prueba documentada.
- El retraso de 10 s es artificial y sirve para que el efecto se vea a simple vista. Sin él, el lag medido en [CQ-14](../rating-lag/README.md) fue de 12 a 18 ms.
- La cartelera no se refresca sola: el promedio nuevo aparece al volver a abrirla o recargarla.

## Cómo repetirlo

Requiere Docker. En PowerShell, desde la raíz del repositorio:

```powershell
$env:CINEMA_SYNCHRONIZATION_MODE = "EVENTUAL"
$env:CINEMA_SYNCHRONIZATION_EVENTUAL_ARTIFICIALDELAY = "10s"
docker compose --profile app up -d --build
docker compose logs -f --tail 0 --no-log-prefix backend
```

1. Abre http://localhost:5173, comprueba que la barra diga «Eventual» y anota el promedio de una película.
2. En «Mis entradas», califica esa película con un número de estrellas que cambie el promedio.
3. Vuelve a «Cartelera» antes de 10 s: el promedio es el anterior.
4. Espera la línea `[SYNC ] EVENTUAL MovieRated` y recarga la página: aparece el promedio nuevo.

Para volver al modo inmediato, cierra esa terminal y ejecuta `docker compose --profile app up -d` en otra.
