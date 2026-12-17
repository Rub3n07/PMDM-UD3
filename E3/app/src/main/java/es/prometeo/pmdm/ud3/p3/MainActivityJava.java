package es.prometeo.pmdm.ud3.p3;

import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;

import java.util.Arrays;
import java.util.Collections;

import es.prometeo.pmdm.ud3.p3.databinding.ActivityMainBinding;

/**
 * E3 · Reproductor de vídeo con subtítulos (Media3 ExoPlayer).
 *  - Nivel 1: PlayerView que reproduce video_prueba.mp4 al abrir la app.
 *  - Nivel 2: lista con vídeo local y en red, Anterior/Siguiente y estado en español.
 *  - Reto: subtítulos VTT, error comprensible con botón Reintentar y posición
 *    conservada al girar la pantalla.
 */
public class MainActivityJava extends AppCompatActivity {

    private static final String TAG = "E3";
    // Vídeo de prueba que usa la app de demostración oficial de Media3 (el mismo de la demo P3)
    private static final String URL_RED = "https://storage.googleapis.com/exoplayer-test-media-0/BigBuckBunny_320x180.mp4";

    private static final String CLAVE_INDICE = "indice";
    private static final String CLAVE_POSICION = "posicion";
    private static final String CLAVE_REPRODUCIR = "reproducir";

    private ActivityMainBinding binding;
    private ExoPlayer player;

    // Lo que hay que recordar para continuar donde se quedó
    private int indice = 0;
    private long posicion = 0L;
    private boolean reproducirAlVolver = true;   // Nivel 1: empieza a sonar al abrir la app

    private final Player.Listener escucha = new Player.Listener() {
        @Override
        public void onPlaybackStateChanged(int playbackState) {
            String texto;
            switch (playbackState) {
                case Player.STATE_IDLE: texto = getString(R.string.estado_inactivo); break;
                case Player.STATE_BUFFERING: texto = getString(R.string.estado_cargando); break;
                case Player.STATE_READY: texto = getString(R.string.estado_listo); break;
                case Player.STATE_ENDED: texto = getString(R.string.estado_terminado); break;
                default: texto = "?";
            }
            binding.txtEstado.setText(getString(R.string.estado, texto));
            Log.d(TAG, "Estado › " + nombreEstado(playbackState));
            if (playbackState == Player.STATE_READY) ocultarError();
        }

        @Override
        public void onIsPlayingChanged(boolean isPlaying) {
            Log.d(TAG, "¿Reproduciendo? " + isPlaying);
        }

        @Override
        public void onMediaItemTransition(@Nullable MediaItem mediaItem, int reason) {
            binding.txtTitulo.setText(mediaItem != null ? mediaItem.mediaMetadata.title : "");
            if (player != null) {
                binding.txtPosicion.setText(getString(R.string.posicion_lista,
                        player.getCurrentMediaItemIndex() + 1, player.getMediaItemCount()));
            }
        }

        @Override
        public void onPlayerError(@NonNull PlaybackException error) {
            // Reto: en vez del código técnico, un mensaje que entienda cualquiera
            Log.e(TAG, "Error de reproducción: " + error.getErrorCodeName(), error);
            mostrarError(mensajeComprensible(error));
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        // Reto: al girar la pantalla la actividad se recrea; recuperamos dónde estaba
        if (savedInstanceState != null) {
            indice = savedInstanceState.getInt(CLAVE_INDICE, 0);
            posicion = savedInstanceState.getLong(CLAVE_POSICION, 0L);
            reproducirAlVolver = savedInstanceState.getBoolean(CLAVE_REPRODUCIR, true);
            Log.d(TAG, "Recuperado tras girar › vídeo " + (indice + 1) + " en " + posicion + " ms");
        }

        // Nivel 2: anterior y siguiente (circular con dos vídeos)
        binding.btnAnterior.setOnClickListener(v -> irA(player == null ? 0
                : (player.getCurrentMediaItemIndex() - 1 + player.getMediaItemCount()) % player.getMediaItemCount()));
        binding.btnSiguiente.setOnClickListener(v -> irA(player == null ? 0
                : (player.getCurrentMediaItemIndex() + 1) % player.getMediaItemCount()));

        // Reto: Reintentar. Tras un error el reproductor queda en IDLE: hay que volver a llamar a prepare()
        binding.btnReintentar.setOnClickListener(v -> {
            if (player != null) {
                Log.d(TAG, "Reintentar › prepare()");
                ocultarError();
                player.prepare();
                player.play();
            }
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        iniciarReproductor();
    }

    @Override
    protected void onStop() {
        super.onStop();
        liberarReproductor();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        // Según la versión de Android se llama antes o después de onStop()
        if (player != null) {
            indice = player.getCurrentMediaItemIndex();
            posicion = player.getCurrentPosition();
            reproducirAlVolver = player.getPlayWhenReady();
        }
        outState.putInt(CLAVE_INDICE, indice);
        outState.putLong(CLAVE_POSICION, posicion);
        outState.putBoolean(CLAVE_REPRODUCIR, reproducirAlVolver);
    }

    private void iniciarReproductor() {
        // Reto: subtítulos VTT para el vídeo local
        MediaItem.SubtitleConfiguration subtitulos = new MediaItem.SubtitleConfiguration.Builder(
                Uri.parse("android.resource://" + getPackageName() + "/" + R.raw.subtitulos))
                .setMimeType(MimeTypes.TEXT_VTT)
                .setLanguage("es")
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)   // que se muestren sin tener que activarlos
                .build();

        MediaItem local = new MediaItem.Builder()
                .setUri("android.resource://" + getPackageName() + "/" + R.raw.video_prueba)
                .setMediaMetadata(new MediaMetadata.Builder().setTitle("Vídeo local · res/raw").build())
                .setSubtitleConfigurations(Collections.singletonList(subtitulos))
                .build();
        MediaItem red = new MediaItem.Builder()
                .setUri(URL_RED)
                .setMediaMetadata(new MediaMetadata.Builder().setTitle("Vídeo en red · Big Buck Bunny").build())
                .build();

        player = new ExoPlayer.Builder(this).build();
        binding.playerView.setPlayer(player);             // la vista muestra vídeo, controles y subtítulos
        player.addListener(escucha);
        player.setMediaItems(Arrays.asList(local, red), indice, posicion);
        player.setPlayWhenReady(reproducirAlVolver);
        player.prepare();                                 // IDLE › BUFFERING › READY
    }

    private void liberarReproductor() {
        if (player != null) {
            indice = player.getCurrentMediaItemIndex();
            posicion = player.getCurrentPosition();
            reproducirAlVolver = player.getPlayWhenReady();
            player.removeListener(escucha);
            player.release();                             // libera los decodificadores
            player = null;
        }
        binding.playerView.setPlayer(null);
    }

    private void irA(int nuevoIndice) {
        if (player == null) return;
        ocultarError();
        player.seekTo(nuevoIndice, 0L);
        // Si el anterior dio error, el reproductor está en IDLE y hay que prepararlo otra vez
        if (player.getPlaybackState() == Player.STATE_IDLE) player.prepare();
        player.play();
    }

    private void mostrarError(String mensaje) {
        binding.txtError.setText(mensaje);
        binding.panelError.setVisibility(View.VISIBLE);
    }

    private void ocultarError() {
        binding.panelError.setVisibility(View.GONE);
    }

    private String mensajeComprensible(PlaybackException error) {
        int codigo = error.errorCode;
        if (codigo == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED
                || codigo == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT) {
            return getString(R.string.error_red);
        } else if (codigo == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS
                || codigo == PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND) {
            return getString(R.string.error_no_encontrado);
        } else if (codigo == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED
                || codigo == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED
                || codigo == PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED) {
            return getString(R.string.error_formato);
        }
        return getString(R.string.error_generico);
    }

    private static String nombreEstado(int estado) {
        switch (estado) {
            case Player.STATE_IDLE: return "IDLE";
            case Player.STATE_BUFFERING: return "BUFFERING";
            case Player.STATE_READY: return "READY";
            case Player.STATE_ENDED: return "ENDED";
            default: return "?";
        }
    }
}
