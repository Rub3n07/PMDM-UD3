# E4 · Grabadora de notas de voz

**Proyecto de partida:** P4_Camara · **Entrega:** 15/12/2026 · **CE:** b, e.

## Niveles completados
- [x] **Nivel 1:** Permiso `RECORD_AUDIO` solicitado al pulsar Grabar, con explicación si ya se había denegado anteriormente. La aplicación controla la denegación sin cerrarse.
- [x] **Nivel 2:** Grabación en formato `.m4a` con MPEG-4 y AAC, mostrando el nombre y tamaño del archivo y permitiendo escuchar la última grabación.
- [x] **Reto:** Cronómetro, medidor de nivel de audio cada 100 ms, descarte de grabaciones inferiores a un segundo y parada automática al pasar a segundo plano.

## Captura

![Captura de E4](Captura%20Ejercicio%204.png)

## Ruta del archivo

Las grabaciones se guardan en la carpeta propia de la aplicación:

`/sdcard/Android/data/es.prometeo.pmdm.ud3.e4/files/Music/`

Se utiliza `getExternalFilesDir(Environment.DIRECTORY_MUSIC)`. Esta ubicación no necesita permisos adicionales de almacenamiento y los archivos se eliminan al desinstalar la aplicación.

## Cómo está hecho
- **Permisos:** Se comprueba `RECORD_AUDIO` y se solicita al usuario cuando pulsa Grabar.
- **Grabación:** Se utiliza `MediaRecorder` con formato MPEG-4 y códec AAC.
- **Nombre y tamaño:** El nombre incluye la fecha y hora de grabación. El tamaño se calcula en KB.
- **Reproducción:** Se utiliza `MediaPlayer` para escuchar la última nota guardada.
- **Cronómetro:** Se utiliza `Chronometer` para mostrar el tiempo de grabación.
- **Medidor:** Se obtiene el nivel de audio mediante `getMaxAmplitude()` cada 100 ms.
- **Duración mínima:** Las grabaciones inferiores a un segundo se descartan.
- **Segundo plano:** La grabación se detiene en `onStop()`.

## Emulador

Para que el micrófono del emulador capte sonido, hay que activar el uso de la entrada de audio del ordenador en los controles del emulador.

## Fuentes
- [Android Developers – MediaRecorder](https://developer.android.com/reference/android/media/MediaRecorder)
- [Android Developers – Solicitar permisos](https://developer.android.com/training/permissions/requesting)
- [Android Developers – Almacenamiento específico de la aplicación](https://developer.android.com/training/data-storage/app-specific)