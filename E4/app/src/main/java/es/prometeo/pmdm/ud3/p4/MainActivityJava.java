package es.prometeo.pmdm.ud3.p4;

import android.Manifest;
import android.content.pm.PackageManager;
import android.media.MediaPlayer;
import android.media.MediaRecorder;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import es.prometeo.pmdm.ud3.p4.databinding.ActivityMainBinding;

/**
 * E4 · Grabadora de notas de voz.
 *  - Nivel 1: RECORD_AUDIO pedido al pulsar Grabar, con explicación si se denegó antes.
 *  - Nivel 2: grabar en nota_AAAAMMDD_HHMMSS.m4a (MPEG_4 + AAC), nombre y KB, escuchar la última.
 *  - Reto: cronómetro, medidor de nivel cada 100 ms, descartar grabaciones de menos de 1 s
 *    y parar al pasar a segundo plano.
 */
public class MainActivityJava extends AppCompatActivity {

    private static final String TAG = "E4";
    private static final long DURACION_MINIMA_MS = 1000;
    private static final int AMPLITUD_MAXIMA = 32767;   // valor máximo de getMaxAmplitude()

    private ActivityMainBinding binding;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private MediaRecorder recorder;
    private MediaPlayer player;
    private File archivoActual;     // el que se está grabando
    private File ultimaNota;        // la última nota válida
    private boolean grabando = false;
    private long inicioGrabacion;

    // Contrato moderno para pedir un permiso: el resultado llega a esta lambda
    private final ActivityResultLauncher<String> pedirPermiso =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), concedido -> {
                Log.d(TAG, "Permiso de micrófono concedido: " + concedido);
                if (concedido) {
                    empezarGrabacion();
                } else {
                    // La app NO se cierra: solo avisamos
                    binding.txtEstado.setText(R.string.sin_permiso);
                }
            });

    // Reto: medidor de nivel, se actualiza cada 100 ms mientras se graba
    private final Runnable medidor = new Runnable() {
        @Override
        public void run() {
            if (recorder != null && grabando) {
                int amplitud = recorder.getMaxAmplitude();   // pico desde la última llamada (0–32767)
                binding.barraNivel.setProgress(amplitud * 100 / AMPLITUD_MAXIMA);
                handler.postDelayed(this, 100);
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.btnGrabar.setOnClickListener(v -> {
            if (grabando) detenerGrabacion();
            else comprobarPermisoYGrabar();
        });
        binding.btnEscuchar.setOnClickListener(v -> escucharUltima());

        // Si ya había notas de otras veces, la última es la de nombre mayor (la fecha va en el nombre)
        ultimaNota = buscarUltimaNota();
        mostrarUltimaNota();
    }

    // ------------------------------------------------------------------
    // Nivel 1: permiso
    // ------------------------------------------------------------------

    private void comprobarPermisoYGrabar() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED) {
            empezarGrabacion();
        } else if (shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO)) {
            // Ya lo denegó una vez: explicamos para qué lo queremos antes de volver a pedirlo
            new AlertDialog.Builder(this)
                    .setTitle(R.string.explicacion_titulo)
                    .setMessage(R.string.explicacion_texto)
                    .setPositiveButton(R.string.continuar, (d, w) -> pedirPermiso.launch(Manifest.permission.RECORD_AUDIO))
                    .setNegativeButton(R.string.cancelar, (d, w) -> binding.txtEstado.setText(R.string.sin_permiso))
                    .show();
        } else {
            pedirPermiso.launch(Manifest.permission.RECORD_AUDIO);
        }
    }

    // ------------------------------------------------------------------
    // Nivel 2: grabar
    // ------------------------------------------------------------------

    private void empezarGrabacion() {
        detenerReproduccion();

        // Carpeta propia de la app: no necesita permiso de almacenamiento
        File carpeta = getExternalFilesDir(Environment.DIRECTORY_MUSIC);
        String fecha = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        archivoActual = new File(carpeta, "nota_" + fecha + ".m4a");

        recorder = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
                ? new MediaRecorder(this)
                : new MediaRecorder();
        // El orden importa: fuente › formato › codificador › archivo › prepare › start
        recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
        recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
        recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
        recorder.setOutputFile(archivoActual.getAbsolutePath());
        try {
            recorder.prepare();
            recorder.start();
        } catch (IOException | RuntimeException e) {
            Log.e(TAG, "No se pudo empezar a grabar", e);
            liberarRecorder();
            archivoActual.delete();
            binding.txtEstado.setText(R.string.error_grabar);
            return;
        }

        grabando = true;
        inicioGrabacion = SystemClock.elapsedRealtime();
        Log.d(TAG, "Grabando en " + archivoActual.getAbsolutePath());

        binding.txtEstado.setText(R.string.grabando);
        binding.btnGrabar.setText(R.string.parar);
        binding.btnEscuchar.setEnabled(false);

        // Reto: cronómetro y medidor de nivel
        binding.crono.setBase(SystemClock.elapsedRealtime());
        binding.crono.start();
        handler.post(medidor);
    }

    private void detenerGrabacion() {
        if (!grabando) return;
        grabando = false;
        long duracion = SystemClock.elapsedRealtime() - inicioGrabacion;

        boolean valida = true;
        try {
            recorder.stop();
        } catch (RuntimeException e) {
            // stop() falla si se para justo después de empezar (no hay audio válido)
            Log.w(TAG, "stop() sin datos válidos", e);
            valida = false;
        }
        liberarRecorder();

        handler.removeCallbacks(medidor);
        binding.crono.stop();
        binding.barraNivel.setProgress(0);
        binding.btnGrabar.setText(R.string.grabar);

        // Reto: menos de 1 s → se descarta
        if (!valida || duracion < DURACION_MINIMA_MS) {
            boolean borrado = archivoActual.delete();
            Log.d(TAG, "Grabación de " + duracion + " ms descartada (borrada=" + borrado + ")");
            binding.txtEstado.setText(R.string.descartada);
            Toast.makeText(this, R.string.descartada, Toast.LENGTH_SHORT).show();
        } else {
            ultimaNota = archivoActual;
            Log.d(TAG, "Nota guardada: " + ultimaNota.getAbsolutePath() + " (" + ultimaNota.length() + " bytes)");
            binding.txtEstado.setText(R.string.guardada);
        }
        mostrarUltimaNota();
    }

    private void liberarRecorder() {
        if (recorder != null) {
            recorder.release();
            recorder = null;
        }
    }

    // ------------------------------------------------------------------
    // Nivel 2: escuchar la última nota
    // ------------------------------------------------------------------

    private void escucharUltima() {
        if (ultimaNota == null || !ultimaNota.exists()) return;
        detenerReproduccion();
        player = new MediaPlayer();
        try {
            player.setDataSource(ultimaNota.getAbsolutePath());
            player.prepare();                  // archivo local y pequeño: se puede preparar directamente
            player.setOnCompletionListener(mp -> {
                detenerReproduccion();
                binding.txtEstado.setText(R.string.fin_escucha);
            });
            player.start();
            binding.txtEstado.setText(R.string.escuchando);
        } catch (IOException e) {
            Log.e(TAG, "No se pudo reproducir la nota", e);
            detenerReproduccion();
        }
    }

    private void detenerReproduccion() {
        if (player != null) {
            player.release();
            player = null;
        }
    }

    // ------------------------------------------------------------------
    // Utilidades
    // ------------------------------------------------------------------

    private File buscarUltimaNota() {
        File carpeta = getExternalFilesDir(Environment.DIRECTORY_MUSIC);
        if (carpeta == null) return null;
        File[] notas = carpeta.listFiles((dir, nombre) -> nombre.startsWith("nota_") && nombre.endsWith(".m4a"));
        if (notas == null) return null;
        File ultima = null;
        for (File f : notas) {
            if (ultima == null || f.getName().compareTo(ultima.getName()) > 0) ultima = f;
        }
        return ultima;
    }

    private void mostrarUltimaNota() {
        if (ultimaNota != null && ultimaNota.exists()) {
            String kb = String.format(Locale.getDefault(), "%.1f", ultimaNota.length() / 1024f);
            binding.txtNota.setText(getString(R.string.ultima_nota, ultimaNota.getName(), kb));
            binding.btnEscuchar.setEnabled(true);
        } else {
            binding.txtNota.setText(R.string.sin_notas);
            binding.btnEscuchar.setEnabled(false);
        }
    }

    // Reto: al pasar a segundo plano se para la grabación (y lo que estuviera sonando)
    @Override
    protected void onStop() {
        super.onStop();
        if (grabando) {
            Log.d(TAG, "onStop › se para la grabación");
            detenerGrabacion();
        }
        detenerReproduccion();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        liberarRecorder();
        detenerReproduccion();
        super.onDestroy();
    }
}
