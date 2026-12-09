package com.example.playon.coach;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.util.Log;

import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * TextToSpeech bawaan Android dalam bahasa Indonesia (plan master bagian 10: suara tanpa AI).
 * Kalimat yang diminta sebelum mesin TTS siap disimpan lalu dibacakan setelah siap. Musik dari
 * app lain dikecilkan sebentar selama kalimat dibacakan.
 */
public class Speaker {

    private static final String TAG = "Speaker";
    private static final Locale INDONESIAN = Locale.forLanguageTag("id-ID");

    private final AudioManager audio;
    private final AudioAttributes attributes = new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build();
    private final AudioFocusRequest focusRequest;
    private final List<String> pending = new ArrayList<>();

    @Nullable private TextToSpeech tts;
    private boolean ready;
    private boolean failed;
    private int counter;
    private int inFlight;

    public Speaker(Context context) {
        audio = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        focusRequest = new AudioFocusRequest.Builder(
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(attributes)
                .build();
        tts = new TextToSpeech(context.getApplicationContext(), this::onInit);
    }

    private void onInit(int status) {
        if (tts == null) {
            return;
        }
        if (status != TextToSpeech.SUCCESS) {
            failed = true;
            pending.clear();
            Log.w(TAG, "TTS tidak tersedia");
            return;
        }
        int lang = tts.setLanguage(INDONESIAN);
        if (lang == TextToSpeech.LANG_MISSING_DATA || lang == TextToSpeech.LANG_NOT_SUPPORTED) {
            // Tetap dibacakan dengan suara bawaan HP; lebih baik daripada diam.
            Log.w(TAG, "Suara bahasa Indonesia belum terpasang");
        }
        tts.setAudioAttributes(attributes);
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override
            public void onStart(String utteranceId) {
            }

            @Override
            public void onDone(String utteranceId) {
                onUtteranceEnded();
            }

            @Override
            public void onError(String utteranceId) {
                onUtteranceEnded();
            }
        });
        ready = true;
        for (String text : pending) {
            speakNow(text, false);
        }
        pending.clear();
    }

    /** Bacakan setelah kalimat sebelumnya selesai. */
    public void say(String text) {
        enqueue(text, false);
    }

    /** Potong kalimat yang sedang dibacakan (misalnya peringatan keluar rute). */
    public void sayNow(String text) {
        enqueue(text, true);
    }

    private void enqueue(String text, boolean flush) {
        if (failed || text == null || text.isEmpty()) {
            return;
        }
        Log.d(TAG, "say: " + text);
        if (!ready) {
            if (flush) {
                pending.clear();
            }
            pending.add(text);
            return;
        }
        speakNow(text, flush);
    }

    private synchronized void speakNow(String text, boolean flush) {
        if (tts == null) {
            return;
        }
        if (inFlight == 0 && audio != null) {
            audio.requestAudioFocus(focusRequest);
        }
        if (flush) {
            inFlight = 0;
        }
        inFlight++;
        Bundle params = new Bundle();
        tts.speak(text, flush ? TextToSpeech.QUEUE_FLUSH : TextToSpeech.QUEUE_ADD, params,
                "playon-" + (++counter));
    }

    /** Dipanggil dari thread TTS. Fokus audio dilepas setelah antrean kosong. */
    private synchronized void onUtteranceEnded() {
        inFlight = Math.max(0, inFlight - 1);
        if (inFlight == 0 && audio != null) {
            audio.abandonAudioFocusRequest(focusRequest);
        }
    }

    public void shutdown() {
        pending.clear();
        if (tts != null) {
            tts.stop();
            tts.shutdown();
            tts = null;
        }
        if (audio != null) {
            audio.abandonAudioFocusRequest(focusRequest);
        }
        ready = false;
    }
}
