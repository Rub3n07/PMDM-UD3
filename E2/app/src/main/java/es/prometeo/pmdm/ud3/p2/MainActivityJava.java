package es.prometeo.pmdm.ud3.p2;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.SeekBar;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import java.io.IOException;
import java.util.Locale;

import es.prometeo.pmdm.ud3.p2.databinding.ActivityMainBinding;

/**
 * E2 · Lista de reproducción que no se rompe con errores.
 *  - Nivel 1: barra de progreso que avanza y permite saltar, con tiempo «0:12 / 0:20».
 *  - Nivel 2: lista circular de tres pistas, Anterior/Siguiente, «2/3 · Título» y paso automático.
 *  - Reto: la pista rota se avisa y se salta sin cerrar la app, el disco gira solo
 *    mientras suena y la pista (y su posición) se mantienen al girar la pantalla.
 */
public class MainActivityJava extends AppCompatActivity {

    private static final String TAG = "E2";

    // Claves para guardar el estado al girar
    private static final String CLAVE_INDICE = "indice";
    private static final String CLAVE_POSICION = "posicion";
    private static final String CLAVE_SONANDO = "sonando";

    private enum Estado { INACTIVO, PREPARANDO, PREPARADO, REPRODUCIENDO, PAUSADO, COMPLETADO, ERROR }

    // La lista: recurso y título de cada pista (la tercera está dañada a propósito)
    private static final int[] PISTAS = { R.raw.pista1, R.raw.pista2, R.raw.pista_rota };
    private static final String[] TITULOS = { "Pista 1", "Pista 2", "Pista rota" };

    private ActivityMainBinding binding;
    private MediaPlayer player;
    private ObjectAnimator giro;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Estado estado = Estado.INACTIVO;

    private int indice = 0;                 // pista actual (0, 1 o 2)
    private int erroresSeguidos = 0;        // para no entrar en un bucle si TODAS fallasen
    private boolean sonabaAlParar = false;  // para recordar si sonaba cuando se giró la pantalla

    private void setEstado(Estado nuevo) {
        estado = nuevo;
        binding.txtEstado.setText(getString(R.string.estado, nuevo.name()));
        Log.d(TAG, "Estado › " + nuevo);
    }

    // Nivel 1: cada 200 ms se lee la posición y se mueve la barra
    private final Runnable actualizador = new Runnable() {
        @Override
        public void run() {
            if (player != null && estado == Estado.REPRODUCIENDO) {
                binding.seek.setProgress(player.getCurrentPosition());
                binding.txtTiempo.setText(tiempo(player.getCurrentPosition(), player.getDuration()));
            }
            handler.postDelayed(this, 200);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        // Animación del disco: rotación infinita a velocidad constante
        giro = ObjectAnimator.ofFloat(binding.imgDisco, View.ROTATION, 0f, 360f);
        giro.setDuration(4000);
        giro.setRepeatCount(ValueAnimator.INFINITE);
        giro.setInterpolator(new LinearInterpolator());

        binding.btnPlayPausa.setOnClickListener(v -> {
            switch (estado) {
                case PREPARADO:
                case PAUSADO:
                case COMPLETADO:
                    reproducir();
                    break;
                case REPRODUCIENDO:
                    pausar();
                    break;
                default:
                    Toast.makeText(this, getString(R.string.no_disponible, estado.name()), Toast.LENGTH_SHORT).show();
            }
        });

        // Nivel 2: anterior y siguiente (lista circular). Si estaba sonando, la nueva suena también.
        binding.btnAnterior.setOnClickListener(v -> {
            erroresSeguidos = 0;
            preparar(anterior(indice), 0, estado == Estado.REPRODUCIENDO);
        });
        binding.btnSiguiente.setOnClickListener(v -> {
            erroresSeguidos = 0;
            preparar(siguiente(indice), 0, estado == Estado.REPRODUCIENDO);
        });

        // Nivel 1: saltar a otro punto moviendo la barra
        binding.seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (fromUser && sePuedeSaltar()) {          // solo si lo mueve la persona
                    player.seekTo(progress);
                    binding.txtTiempo.setText(tiempo(progress, player.getDuration()));
                }
            }
            @Override public void onStartTrackingTouch(SeekBar sb) { }
            @Override public void onStopTrackingTouch(SeekBar sb) { }
        });

        // Reto: si venimos de girar la pantalla, recuperamos pista, posición y si sonaba
        if (savedInstanceState != null) {
            int i = savedInstanceState.getInt(CLAVE_INDICE, 0);
            int pos = savedInstanceState.getInt(CLAVE_POSICION, 0);
            boolean sonando = savedInstanceState.getBoolean(CLAVE_SONANDO, false);
            Log.d(TAG, "Recuperado tras girar › pista " + (i + 1) + " en " + mmss(pos) + " sonando=" + sonando);
            preparar(i, pos, sonando);
        } else {
            preparar(0, 0, false);
        }
    }

    private int siguiente(int i) { return (i + 1) % PISTAS.length; }
    private int anterior(int i) { return (i - 1 + PISTAS.length) % PISTAS.length; }

    private boolean sePuedeSaltar() {
        return player != null && (estado == Estado.PREPARADO || estado == Estado.REPRODUCIENDO
                || estado == Estado.PAUSADO || estado == Estado.COMPLETADO);
    }

    /**
     * Prepara la pista nº i de la lista.
     * @param posicionInicial ms desde donde empezar (0 = desde el principio)
     * @param reproducirAlTerminar si true, empieza a sonar en cuanto esté preparada
     */
    private void preparar(int i, int posicionInicial, boolean reproducirAlTerminar) {
        liberar();
        indice = i;
        binding.txtPista.setText(getString(R.string.pista, indice + 1, PISTAS.length, TITULOS[indice]));

        Uri uri = Uri.parse("android.resource://" + getPackageName() + "/" + PISTAS[indice]);
        player = new MediaPlayer();
        player.setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build());

        player.setOnPreparedListener(mp -> {
            erroresSeguidos = 0;
            setEstado(Estado.PREPARADO);
            binding.seek.setMax(mp.getDuration());
            if (posicionInicial > 0) mp.seekTo(posicionInicial);
            binding.seek.setProgress(posicionInicial);
            binding.txtTiempo.setText(tiempo(posicionInicial, mp.getDuration()));
            if (reproducirAlTerminar) reproducir();
        });

        // Nivel 2: al terminar una pista, pasa sola a la siguiente y suena
        player.setOnCompletionListener(mp -> {
            setEstado(Estado.COMPLETADO);
            giro.pause();
            handler.post(() -> preparar(siguiente(indice), 0, true));
        });

        // Reto: la pista dañada se avisa y se salta; la app no se cierra
        player.setOnErrorListener((mp, what, extra) -> {
            Log.e(TAG, "Error en «" + TITULOS[indice] + "»: what=" + what + " extra=" + extra);
            saltarPorError();
            return true;   // true = error gestionado aquí (NO se llama a onCompletion)
        });

        try {
            player.setDataSource(this, uri);
            setEstado(Estado.PREPARANDO);
            player.prepareAsync();               // no bloquea la interfaz: avisa en onPrepared
        } catch (IOException e) {
            Log.e(TAG, "No se pudo abrir «" + TITULOS[indice] + "»", e);
            saltarPorError();
        }
    }

    private void saltarPorError() {
        setEstado(Estado.ERROR);
        giro.pause();
        Toast.makeText(this, getString(R.string.error_pista, TITULOS[indice]), Toast.LENGTH_LONG).show();
        erroresSeguidos++;
        if (erroresSeguidos >= PISTAS.length) {
            Log.e(TAG, "Ninguna pista se puede reproducir: me detengo");
            return;
        }
        // Se hace con post() para no liberar el reproductor dentro de su propio escuchador
        handler.post(() -> preparar(siguiente(indice), 0, true));
    }

    private void reproducir() {
        player.start();
        setEstado(Estado.REPRODUCIENDO);
        binding.btnPlayPausa.setText(R.string.pausa);
        if (giro.isStarted()) giro.resume(); else giro.start();   // el disco gira solo si suena
    }

    private void pausar() {
        player.pause();
        setEstado(Estado.PAUSADO);
        binding.btnPlayPausa.setText(R.string.play);
        giro.pause();
    }

    private void liberar() {
        if (player != null) {
            player.release();
            player = null;
        }
        giro.cancel();
        binding.imgDisco.setRotation(0f);
        binding.btnPlayPausa.setText(R.string.play);
        setEstado(Estado.INACTIVO);
    }

    private static String mmss(int ms) {
        return String.format(Locale.getDefault(), "%d:%02d", ms / 60000, ms / 1000 % 60);
    }

    private static String tiempo(int actualMs, int totalMs) {
        return mmss(actualMs) + " / " + mmss(totalMs);
    }

    @Override
    protected void onStart() {
        super.onStart();
        sonabaAlParar = false;
        handler.post(actualizador);
    }

    @Override
    protected void onStop() {
        super.onStop();
        handler.removeCallbacks(actualizador);
        sonabaAlParar = (estado == Estado.REPRODUCIENDO);
        if (estado == Estado.REPRODUCIENDO) pausar();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        int posicion = sePuedeSaltar() ? player.getCurrentPosition() : 0;
        outState.putInt(CLAVE_INDICE, indice);
        outState.putInt(CLAVE_POSICION, posicion);
        outState.putBoolean(CLAVE_SONANDO, estado == Estado.REPRODUCIENDO || sonabaAlParar);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        liberar();
        super.onDestroy();
    }
}
