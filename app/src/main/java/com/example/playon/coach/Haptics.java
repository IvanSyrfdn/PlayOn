package com.example.playon.coach;

import android.content.Context;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;

import androidx.annotation.Nullable;

/** Getar untuk peringatan keluar rute. Diam saja kalau HP tidak punya motor getar. */
public class Haptics {

    /** Dua getaran pendek: beda dari getar notifikasi biasa. */
    private static final long[] OFF_ROUTE = {0, 250, 150, 250};
    /** Satu getaran singkat: kembali ke rute. */
    private static final long[] BACK = {0, 80};

    @Nullable private final Vibrator vibrator;

    public Haptics(Context context) {
        Vibrator v;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            VibratorManager vm = (VibratorManager) context.getSystemService(
                    Context.VIBRATOR_MANAGER_SERVICE);
            v = vm == null ? null : vm.getDefaultVibrator();
        } else {
            v = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
        }
        vibrator = v != null && v.hasVibrator() ? v : null;
    }

    public void offRoute() {
        play(OFF_ROUTE);
    }

    public void backOnRoute() {
        play(BACK);
    }

    private void play(long[] pattern) {
        if (vibrator != null) {
            vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1));
        }
    }
}
