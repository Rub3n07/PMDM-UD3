# E3 · Reproductor de vídeo con subtítulos

**Proyecto de partida:** P3_Video · **Entrega:** 11/12/2026 · **CE:** e, g.

## Niveles completados
- [x] **Nivel 1:** `PlayerView` que reproduce `video_prueba.mp4` al abrir la aplicación.
- [x] **Nivel 2:** Lista con un vídeo local y otro en red, botones Anterior y Siguiente y estados en español.
- [x] **Reto:** Subtítulos VTT, mensajes de error comprensibles con botón Reintentar y conservación de la posición al girar la pantalla.

## Captura

![Captura de E3](Captura%20Ejercicio%203.png)

## Secuencia de estados en Logcat

Utilizando el filtro `tag:E3`, se pueden observar los estados del reproductor:

- **BUFFERING:** el vídeo está cargando.
- **READY:** el vídeo está preparado para reproducirse.
- **ENDED:** el vídeo ha terminado.
- **IDLE:** el reproductor está inactivo, por ejemplo, después de un error.

También aparece el mensaje `¿Reproduciendo? true` cuando el reproductor está reproduciendo.

Al producirse un error de conexión al reproducir el vídeo en red, se muestra un mensaje de error y el estado vuelve a `IDLE`. El botón Reintentar permite volver a preparar el reproductor.

## Cómo está hecho
- **Lista:** Se utilizan dos `MediaItem`, uno para el vídeo local y otro para el vídeo de Internet, dentro de un `ExoPlayer`.
- **Controles:** Los botones Anterior y Siguiente permiten cambiar de vídeo.
- **Estados:** `onPlaybackStateChanged()` detecta los cambios de estado y muestra los mensajes correspondientes en español.
- **Subtítulos:** Se utiliza un archivo VTT (`subtitulos.vtt`) asociado al vídeo local mediante `MediaItem.SubtitleConfiguration`.
- **Errores:** `onPlayerError()` detecta los errores y muestra un mensaje comprensible junto al botón Reintentar.
- **Rotación:** Se guarda el índice del vídeo, su posición y si estaba reproduciéndose para recuperar la reproducción al girar la pantalla.
- **Ciclo de vida:** El reproductor se crea en `onStart()` y se libera en `onStop()`.

## Fuentes
- [Android Developers – Media3 ExoPlayer](https://developer.android.com/media/media3/exoplayer/hello-world)
- [Android Developers – Eventos del reproductor](https://developer.android.com/media/media3/exoplayer/listening-to-player-events)
- [Android Developers – Media items y subtítulos](https://developer.android.com/media/media3/exoplayer/media-items)