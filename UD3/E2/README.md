# E2 · Lista de reproducción que no se rompe con errores

**Proyecto de partida:** P2_Reproductor · **Entrega:** 04/12/2026 · **CE:** e, f, g.

## Niveles completados
- [x] **Nivel 1:** Barra de progreso que avanza cada 200 ms y permite cambiar la posición de la canción. Muestra el tiempo transcurrido y la duración total.
- [x] **Nivel 2:** Lista circular de tres canciones, botones Anterior y Siguiente, indicador de canción actual y reproducción automática de la siguiente pista.
- [x] **Reto:** Aviso y salto automático de `pista_rota.mp3`, disco giratorio mientras suena la música y conservación de la pista y posición al girar la pantalla.

## Captura

![Captura de E2](Captura%20Ejercicio%202.png)

## ¿Qué pasa si `onError()` devuelve `false`?

Si devuelve `false`, el error no se considera gestionado y `MediaPlayer` puede ejecutar también su comportamiento predeterminado. En esta aplicación devolver `false` podría provocar que se ejecutase también `onCompletion()`, haciendo que se saltase otra canción por error. Por eso se devuelve `true`, indicando que la aplicación ya ha gestionado el problema.

## Cómo está hecho
- **Lista:** Se utilizan dos arrays, uno con los recursos de audio y otro con los títulos. La lista es circular mediante operaciones de módulo.
- **Pistas:** Se utilizan `pista1.mp3`, `pista2.mp3` y `pista_rota.mp3`, que está dañada intencionadamente.
- **Reproducción automática:** `onCompletion()` prepara la siguiente canción cuando termina la actual.
- **Errores:** `onError()` muestra un Toast y salta a la siguiente pista. También se controla el número de errores consecutivos para evitar bucles infinitos.
- **Disco:** Se utiliza `ObjectAnimator` para girarlo mientras se reproduce la música y pausarlo cuando se detiene.
- **Rotación:** Se guarda la canción seleccionada, su posición y si estaba reproduciéndose mediante `onSaveInstanceState()`, para recuperarlos después.

## Fuentes
- [Android Developers – MediaPlayer](https://developer.android.com/reference/android/media/MediaPlayer)
- [Android Developers – Animación de propiedades](https://developer.android.com/develop/ui/views/animations/prop-animation)