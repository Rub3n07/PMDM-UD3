# E5 · Editor de fotos con filtros y exportación

## Niveles completados
- [x] **Nivel 1:** Selector de fotos, reducción de tamaño de imagen e interruptor de escala de grises.
- [x] **Nivel 2:** Ajuste de brillo y contraste y rotación de 90°.
- [x] **Reto:** Comparación de JPEG, PNG y WebP y guardado de imágenes en `Pictures/UD3` mediante MediaStore.

## Captura

![Captura de E5](Captura%20Ejercicio%205.png)

## ¿Qué formato usaría?
- **Para una galería de fotos:** JPEG o WebP con calidad aproximada de 80, porque permiten reducir el tamaño manteniendo una buena calidad visual.
- **Para un icono con transparencia:** PNG, porque conserva la transparencia y los bordes sin pérdida de calidad.

## ¿Cómo está hecho?
- Selector de imágenes mediante `ActivityResultContracts.PickVisualMedia`.
- Reducción de imágenes con `BitmapFactory` e `inSampleSize`.
- Filtros de brillo, contraste y escala de grises mediante `ColorMatrix`.
- Rotación mediante `Matrix.postRotate(90)`.
- Comparación de formatos mediante `ByteArrayOutputStream` y medición con `System.nanoTime()`.
- Guardado en la galería mediante MediaStore.

## Fuentes
- Android Developers – Photo Picker.
- Android Developers – BitmapFactory.
- Android Developers – ColorMatrix.
- Android Developers – MediaStore.
