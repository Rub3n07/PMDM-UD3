package es.prometeo.pmdm.ud3.p1;

import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.SoundPool;
import android.os.Bundle;
import android.util.Log;
import android.widget.SeekBar;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import java.util.Locale;

import es.prometeo.pmdm.ud3.p1.databinding.ActivityMainBinding;

/**
 * E1 · Botonera de sonidos con música de fondo.
 *  - Nivel 1: tres efectos con un único SoundPool que se pueden solapar.
 *  - Nivel 2: música en bucle (MediaPlayer) con Play/Pausa y volumen 0–100.
 *  - Reto: velocidad de los efectos (0,5x–2,0x), interruptor «Silencio» y
 *    recursos creados en onStart() y liberados en onStop().
 */
public class MainActivityJava extends AppCompatActivity {

    private static final String TAG = "E1";
    private static final String CLAVE_POSICION = "posicion_musica";

    private ActivityMainBinding binding;

    // ---- SoundPool (efectos cortos) ----
    private SoundPool soundPool;
    private int idBeep, idBoing, idTambor;
    private int efectosListos = 0;

    // ---- MediaPlayer (música de fondo) ----
    private MediaPlayer musica;
    private int posicionMusica = 0;      // para continuar donde se quedó al volver

    // ---- Ajustes que elige la persona ----
    private int volumen = 70;            // 0–100
    private float velocidad = 1.0f;      // 0,5–2,0
    private boolean silencio = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        if (savedInstanceState != null) {
            posicionMusica = savedInstanceState.getInt(CLAVE_POSICION, 0);
        }

        // Nivel 1: cada botón hace sonar su efecto (los tres usan el MISMO SoundPool)
        binding.btnBeep.setOnClickListener(v -> reproducirEfecto(idBeep));
        binding.btnBoing.setOnClickListener(v -> reproducirEfecto(idBoing));
        binding.btnTambor.setOnClickListener(v -> reproducirEfecto(idTambor));

        // Nivel 2: Play/Pausa de la música
        binding.btnPlayPausa.setOnClickListener(v -> alternarMusica());

        // Nivel 2: volumen de 0 a 100 con el porcentaje en pantalla
        binding.seekVolumen.setMax(100);
        binding.seekVolumen.setProgress(volumen);
        mostrarVolumen();
        binding.seekVolumen.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                volumen = progress;
                mostrarVolumen();
                aplicarVolumenMusica();
            }
            @Override public void onStartTrackingTouch(SeekBar sb) { }
            @Override public void onStopTrackingTouch(SeekBar sb) { }
        });

        // Reto: velocidad de 0,5x a 2,0x. La SeekBar va de 0 a 15 → velocidad = 0,5 + progreso/10
        binding.seekVelocidad.setMax(15);
        binding.seekVelocidad.setProgress(5);   // 0,5 + 0,5 = 1,0x
        mostrarVelocidad();
        binding.seekVelocidad.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                velocidad = 0.5f + progress / 10f;
                mostrarVelocidad();
            }
            @Override public void onStartTrackingTouch(SeekBar sb) { }
            @Override public void onStopTrackingTouch(SeekBar sb) { }
        });

        // Reto: interruptor «Silencio» (silencia efectos y música sin perder el volumen elegido)
        binding.switchSilencio.setOnCheckedChangeListener((boton, marcado) -> {
            silencio = marcado;
            aplicarVolumenMusica();
            Log.d(TAG, "Silencio › " + silencio);
        });
    }

    // ------------------------------------------------------------------
    // Ciclo de vida (Reto): los recursos de audio solo existen mientras la app se ve
    // ------------------------------------------------------------------

    @Override
    protected void onStart() {
        super.onStart();
        crearRecursos();
    }

    @Override
    protected void onStop() {
        super.onStop();
        liberarRecursos();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        // Según la versión de Android esto se llama antes o después de onStop()
        int posicion = (musica != null) ? musica.getCurrentPosition() : posicionMusica;
        outState.putInt(CLAVE_POSICION, posicion);
    }

    private void crearRecursos() {
        // SoundPool: describimos el tipo de sonido con AudioAttributes
        AudioAttributes atributos = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        soundPool = new SoundPool.Builder()
                .setMaxStreams(4)               // máximo 4 efectos sonando a la vez
                .setAudioAttributes(atributos)
                .build();

        // La carga es asíncrona: avisa cuando cada efecto está listo
        efectosListos = 0;
        binding.txtEfectos.setText(R.string.efectos_cargando);
        soundPool.setOnLoadCompleteListener((pool, sampleId, status) -> {
            Log.d(TAG, "Efecto " + sampleId + " cargado (status=" + status + ")");
            if (status == 0) efectosListos++;
            binding.txtEfectos.setText(getString(R.string.efectos_listos, efectosListos));
        });
        idBeep = soundPool.load(this, R.raw.efecto_beep, 1);
        idBoing = soundPool.load(this, R.raw.efecto_boing, 1);
        idTambor = soundPool.load(this, R.raw.efecto_tambor, 1);

        // MediaPlayer: create() devuelve el reproductor ya preparado
        musica = MediaPlayer.create(this, R.raw.pista1);
        if (musica != null) {
            musica.setLooping(true);            // música en bucle
            musica.seekTo(posicionMusica);      // seguimos donde se quedó
            aplicarVolumenMusica();
        }
        binding.btnPlayPausa.setText(R.string.play);
        mostrarMusica(getString(R.string.estado_parada));
        Log.d(TAG, "onStart › SoundPool y MediaPlayer creados");
    }

    private void liberarRecursos() {
        if (musica != null) {
            posicionMusica = musica.getCurrentPosition();
            musica.release();                   // libera el decodificador y la memoria nativa
            musica = null;
        }
        if (soundPool != null) {
            soundPool.release();
            soundPool = null;
        }
        Log.d(TAG, "onStop › SoundPool y MediaPlayer liberados");
    }

    // ------------------------------------------------------------------
    // Efectos
    // ------------------------------------------------------------------

    private void reproducirEfecto(int idEfecto) {
        if (soundPool == null) return;
        if (silencio) {
            Log.d(TAG, "Efecto " + idEfecto + " no suena: modo silencio");
            return;
        }
        // play(id, volIzq, volDer, prioridad, repeticiones, velocidad)
        int stream = soundPool.play(idEfecto, 1f, 1f, 1, 0, velocidad);
        Log.d(TAG, "Efecto " + idEfecto + " › stream " + stream + " a " + velocidad + "x");
    }

    // ------------------------------------------------------------------
    // Música
    // ------------------------------------------------------------------

    private void alternarMusica() {
        if (musica == null) return;
        if (musica.isPlaying()) {
            musica.pause();
            binding.btnPlayPausa.setText(R.string.play);
            mostrarMusica(getString(R.string.estado_pausa));
        } else {
            musica.start();
            binding.btnPlayPausa.setText(R.string.pausa);
            mostrarMusica(getString(R.string.estado_sonando));
        }
    }

    private void aplicarVolumenMusica() {
        if (musica == null) return;
        float v = silencio ? 0f : volumen / 100f;   // setVolume trabaja de 0.0 a 1.0
        musica.setVolume(v, v);
    }

    private void mostrarMusica(String estado) {
        binding.txtMusica.setText(getString(R.string.musica_estado, estado));
        Log.d(TAG, "Música › " + estado);
    }

    private void mostrarVolumen() {
        binding.txtVolumen.setText(getString(R.string.volumen, volumen));
    }

    private void mostrarVelocidad() {
        binding.txtVelocidad.setText(getString(R.string.velocidad,
                String.format(Locale.getDefault(), "%.1f", velocidad)));
    }
}
