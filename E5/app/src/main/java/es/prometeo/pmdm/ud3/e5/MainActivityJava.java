package es.prometeo.pmdm.ud3.e5;

import android.content.ContentValues;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Log;
import android.widget.SeekBar;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.RequiresApi;
import androidx.appcompat.app.AppCompatActivity;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import es.prometeo.pmdm.ud3.e5.databinding.ActivityMainBinding;

/**
 * E5 · Editor de fotos con filtros y exportación.
 *  - Nivel 1: selector de fotos del sistema, carga reducida (lado mayor por debajo de 1080 px,
 *    inSampleSize en Logcat) e interruptor de escala de grises.
 *  - Nivel 2: SeekBar de brillo y de contraste y botón de rotar 90°.
 *  - Reto: comparar KB y ms de JPEG, PNG y WebP según la calidad y guardar en la
 *    galería (Pictures/UD3) con MediaStore.
 */
public class MainActivityJava extends AppCompatActivity {

    private static final String TAG = "E5";
    private static final int LADO_MAXIMO = 1080;   // el lado mayor tiene que quedar por debajo

    private ActivityMainBinding binding;
    private Bitmap base;            // foto cargada (ya reducida y, si acaso, rotada)

    // Ajustes del filtro
    private boolean gris = false;
    private float brillo = 0f;      // -100 … +100
    private float contraste = 1f;   // 0,0 … 2,0
    private int calidad = 80;       // 0 … 100

    // Nivel 1: selector de fotos del sistema (no necesita permisos)
    private final ActivityResultLauncher<PickVisualMediaRequest> selectorFotos =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri == null) {
                    Log.d(TAG, "No se eligió ninguna foto");
                    return;
                }
                try {
                    base = cargarReducida(uri);
                    binding.imagen.setImageBitmap(base);
                    aplicarFiltro();
                    binding.txtInfo.setText(getString(R.string.info_foto, base.getWidth(), base.getHeight()));
                } catch (IOException e) {
                    Log.e(TAG, "No se pudo cargar la foto", e);
                    Toast.makeText(this, R.string.error_cargar, Toast.LENGTH_SHORT).show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.btnElegir.setOnClickListener(v -> selectorFotos.launch(new PickVisualMediaRequest.Builder()
                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                .build()));

        // Nivel 1: escala de grises
        binding.switchGris.setOnCheckedChangeListener((boton, marcado) -> {
            gris = marcado;
            aplicarFiltro();
        });

        // Nivel 2: brillo (0–200, el centro 100 = sin cambio) y contraste (0–200 → 0,0–2,0)
        binding.seekBrillo.setMax(200);
        binding.seekBrillo.setProgress(100);
        binding.seekBrillo.setOnSeekBarChangeListener(new SimpleSeek() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                brillo = progress - 100;
                binding.txtBrillo.setText(getString(R.string.brillo, progress - 100));
                aplicarFiltro();
            }
        });
        binding.seekContraste.setMax(200);
        binding.seekContraste.setProgress(100);
        binding.seekContraste.setOnSeekBarChangeListener(new SimpleSeek() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                contraste = progress / 100f;
                binding.txtContraste.setText(getString(R.string.contraste,
                        String.format(Locale.getDefault(), "%.2f", contraste)));
                aplicarFiltro();
            }
        });
        binding.txtBrillo.setText(getString(R.string.brillo, 0));
        binding.txtContraste.setText(getString(R.string.contraste, String.format(Locale.getDefault(), "%.2f", 1f)));

        // Nivel 2: rotar 90°
        binding.btnRotar.setOnClickListener(v -> rotar());

        // Reto: calidad, comparativa y guardado
        binding.seekCalidad.setMax(100);
        binding.seekCalidad.setProgress(calidad);
        binding.txtCalidad.setText(getString(R.string.calidad, calidad));
        binding.seekCalidad.setOnSeekBarChangeListener(new SimpleSeek() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                calidad = progress;
                binding.txtCalidad.setText(getString(R.string.calidad, calidad));
            }
        });
        binding.btnComparar.setOnClickListener(v -> comparar());
        binding.btnGuardar.setOnClickListener(v -> guardarEnGaleria());
    }

    // ------------------------------------------------------------------
    // Nivel 1: carga reducida en dos pasadas
    // ------------------------------------------------------------------

    private Bitmap cargarReducida(Uri uri) throws IOException {
        // 1ª pasada: solo leemos las medidas, sin cargar los píxeles en memoria
        BitmapFactory.Options opciones = new BitmapFactory.Options();
        opciones.inJustDecodeBounds = true;
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            BitmapFactory.decodeStream(in, null, opciones);
        }
        int ancho = opciones.outWidth;
        int alto = opciones.outHeight;
        if (ancho <= 0 || alto <= 0) throw new IOException("No es una imagen válida");

        // inSampleSize: potencia de 2 hasta que el lado mayor quede por debajo de 1080 px
        int ladoMayor = Math.max(ancho, alto);
        int inSampleSize = 1;
        while ((ladoMayor + inSampleSize - 1) / inSampleSize >= LADO_MAXIMO) {
            inSampleSize *= 2;
        }

        // 2ª pasada: ahora sí cargamos, ya reducida
        opciones.inJustDecodeBounds = false;
        opciones.inSampleSize = inSampleSize;
        Bitmap bitmap;
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            bitmap = BitmapFactory.decodeStream(in, null, opciones);
        }
        if (bitmap == null) throw new IOException("No se pudo decodificar la imagen");

        Log.d(TAG, "Original " + ancho + "x" + alto + " › inSampleSize=" + inSampleSize
                + " › cargada " + bitmap.getWidth() + "x" + bitmap.getHeight());
        return bitmap;
    }

    // ------------------------------------------------------------------
    // Filtros con ColorMatrix
    // ------------------------------------------------------------------

    /** Matriz de color: primero brillo y contraste y, si está activado, después el gris. */
    private ColorMatrix matriz() {
        // Contraste c alrededor del gris medio (128) y brillo sumado a R, G y B
        float c = contraste;
        float t = (1f - c) * 128f + brillo;
        ColorMatrix resultado = new ColorMatrix(new float[] {
                c, 0, 0, 0, t,
                0, c, 0, 0, t,
                0, 0, c, 0, t,
                0, 0, 0, 1, 0
        });
        if (gris) {
            ColorMatrix escalaGrises = new ColorMatrix();
            escalaGrises.setSaturation(0f);           // saturación 0 = escala de grises
            resultado.postConcat(escalaGrises);       // se aplica después del brillo/contraste
        }
        return resultado;
    }

    /** Vista previa: el filtro se aplica a la ImageView (rápido, no crea bitmaps nuevos). */
    private void aplicarFiltro() {
        if (base == null) return;
        binding.imagen.setColorFilter(new ColorMatrixColorFilter(matriz()));
    }

    /** Para exportar sí hace falta un bitmap nuevo con el filtro «pintado» en los píxeles. */
    private Bitmap generarResultado() {
        Bitmap resultado = Bitmap.createBitmap(base.getWidth(), base.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas lienzo = new Canvas(resultado);
        Paint pincel = new Paint(Paint.FILTER_BITMAP_FLAG);
        pincel.setColorFilter(new ColorMatrixColorFilter(matriz()));
        lienzo.drawBitmap(base, 0, 0, pincel);
        return resultado;
    }

    private void rotar() {
        if (base == null) return;
        Matrix giro = new Matrix();
        giro.postRotate(90);
        base = Bitmap.createBitmap(base, 0, 0, base.getWidth(), base.getHeight(), giro, true);
        binding.imagen.setImageBitmap(base);
        binding.txtInfo.setText(getString(R.string.info_foto, base.getWidth(), base.getHeight()));
        Log.d(TAG, "Rotada 90° › " + base.getWidth() + "x" + base.getHeight());
    }

    // ------------------------------------------------------------------
    // Reto: comparativa de formatos y guardado
    // ------------------------------------------------------------------

    @SuppressWarnings("deprecation")
    private static Bitmap.CompressFormat formatoWebp() {
        // WEBP quedó obsoleto en Android 11: se sustituye por WEBP_LOSSY / WEBP_LOSSLESS
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                ? Bitmap.CompressFormat.WEBP_LOSSY
                : Bitmap.CompressFormat.WEBP;
    }

    private void comparar() {
        if (base == null) {
            Toast.makeText(this, R.string.primero_foto, Toast.LENGTH_SHORT).show();
            return;
        }
        Bitmap resultado = generarResultado();
        String[] nombres = { "JPEG", "PNG", "WebP" };
        Bitmap.CompressFormat[] formatos = { Bitmap.CompressFormat.JPEG, Bitmap.CompressFormat.PNG, formatoWebp() };

        StringBuilder tabla = new StringBuilder();
        tabla.append(String.format(Locale.getDefault(), "%-5s %7s %10s %7s%n", "Form.", "Calidad", "Tamaño", "Tiempo"));
        for (int i = 0; i < formatos.length; i++) {
            ByteArrayOutputStream salida = new ByteArrayOutputStream();
            long inicio = System.nanoTime();
            resultado.compress(formatos[i], calidad, salida);   // PNG ignora la calidad (sin pérdida)
            long ms = (System.nanoTime() - inicio) / 1_000_000;
            float kb = salida.size() / 1024f;
            tabla.append(String.format(Locale.getDefault(), "%-5s %7d %7.1f KB %4d ms%n", nombres[i], calidad, kb, ms));
            Log.d(TAG, nombres[i] + " calidad " + calidad + " › " + kb + " KB en " + ms + " ms");
        }
        tabla.append(getString(R.string.medidas, resultado.getWidth(), resultado.getHeight()));
        binding.txtComparativa.setText(tabla.toString());
    }

    private void guardarEnGaleria() {
        if (base == null) {
            Toast.makeText(this, R.string.primero_foto, Toast.LENGTH_SHORT).show();
            return;
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            // RELATIVE_PATH e IS_PENDING existen desde Android 10 (API 29)
            Toast.makeText(this, R.string.requiere_android10, Toast.LENGTH_LONG).show();
            return;
        }
        guardarConMediaStore();
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private void guardarConMediaStore() {
        // Formato elegido en los botones de opción
        Bitmap.CompressFormat formato;
        String extension;
        String mime;
        int elegido = binding.grupoFormato.getCheckedRadioButtonId();
        if (elegido == R.id.radioPng) {
            formato = Bitmap.CompressFormat.PNG; extension = ".png"; mime = "image/png";
        } else if (elegido == R.id.radioWebp) {
            formato = formatoWebp(); extension = ".webp"; mime = "image/webp";
        } else {
            formato = Bitmap.CompressFormat.JPEG; extension = ".jpg"; mime = "image/jpeg";
        }

        String fecha = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        String nombre = "UD3_" + fecha + extension;

        ContentValues valores = new ContentValues();
        valores.put(MediaStore.Images.Media.DISPLAY_NAME, nombre);
        valores.put(MediaStore.Images.Media.MIME_TYPE, mime);
        valores.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/UD3");
        valores.put(MediaStore.Images.Media.IS_PENDING, 1);   // «en preparación»: la galería aún no la muestra

        Uri uri = getContentResolver().insert(
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), valores);
        if (uri == null) {
            Toast.makeText(this, R.string.error_guardar, Toast.LENGTH_SHORT).show();
            return;
        }
        try (OutputStream salida = getContentResolver().openOutputStream(uri)) {
            if (salida == null) throw new IOException("No se pudo abrir el archivo de destino");
            generarResultado().compress(formato, calidad, salida);
        } catch (IOException e) {
            Log.e(TAG, "Error al guardar", e);
            getContentResolver().delete(uri, null, null);     // no dejamos un archivo a medias
            Toast.makeText(this, R.string.error_guardar, Toast.LENGTH_SHORT).show();
            return;
        }
        valores.clear();
        valores.put(MediaStore.Images.Media.IS_PENDING, 0);   // terminado: ya aparece en la galería
        getContentResolver().update(uri, valores, null, null);

        Log.d(TAG, "Guardada en Pictures/UD3/" + nombre + " › " + uri);
        Toast.makeText(this, getString(R.string.guardada, nombre), Toast.LENGTH_LONG).show();
    }

    /** Para no repetir los dos métodos vacíos en cada SeekBar. */
    private abstract static class SimpleSeek implements SeekBar.OnSeekBarChangeListener {
        @Override public void onStartTrackingTouch(SeekBar sb) { }
        @Override public void onStopTrackingTouch(SeekBar sb) { }
    }
}
