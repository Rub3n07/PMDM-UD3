# E1 · Botonera de sonidos con música de fondo

**Proyecto de partida:** P1_Sonidos · **Entrega:** 01/12/2026 · **CE:** a, g.

## Niveles completados
- [x] **Nivel 1:** Tres botones grandes (96 dp) que reproducen tres efectos con un único `SoundPool`, permitiendo que los sonidos se solapen.
- [x] **Nivel 2:** Botón Play/Pausa para música en bucle con `MediaPlayer` y `SeekBar` de volumen de 0 a 100 con porcentaje.
- [x] **Reto:** Velocidad de los efectos de 0,5x a 2,0x, interruptor de silencio y gestión de recursos en `onStart()` y `onStop()`.

## Captura

![Captura de E1](Captura%20ejercicio%201.png)

## ¿Qué hace `setMaxStreams()`?

`setMaxStreams(4)` establece el número máximo de efectos que pueden sonar simultáneamente en el `SoundPool`. Si se supera ese límite, se interrumpe uno de los sonidos para dejar sitio al nuevo. Si se establece en 1, los efectos no podrán solaparse.

## Cómo está hecho
- **Efectos:** Un único `SoundPool` carga los tres archivos `.wav`.
- **Velocidad:** Se modifica mediante el parámetro de velocidad de `play()`, con valores entre 0,5x y 2,0x.
- **Volumen:** Se controla con `MediaPlayer.setVolume()`, convirtiendo el valor de la barra a un rango de 0 a 1.
- **Silencio:** Desactiva los efectos y pone la música a volumen 0 sin perder el volumen seleccionado.
- **Ciclo de vida:** Los reproductores se crean en `onStart()` y se liberan en `onStop()`, guardando la posición de la música.
- **Logcat:** Se pueden consultar los mensajes utilizando el filtro `tag:E1`.

## Fuentes
- [Android Developers – SoundPool](https://developer.android.com/reference/android/media/SoundPool)
- [Android Developers – MediaPlayer](https://developer.android.com/reference/android/media/MediaPlayer)
