package com.example.playon.domain;

/**
 * Kapan tombol Start boleh ditekan (plan master bagian 8): aktif setelah akurasi ≤ 20 m.
 * Kalau 30 detik tidak juga dapat sinyal bagus, Start boleh ditekan dengan peringatan.
 */
public final class GpsReadiness {

    public static final float READY_ACCURACY_M = 20f;
    public static final long WAIT_LIMIT_MS = 30_000;
    /** Fix lebih tua dari ini tidak dianggap (misalnya lokasi cache dari kemarin). */
    public static final long MAX_FIX_AGE_MS = 10_000;

    private long waitingSince = -1;
    private float lastAccuracy = Float.NaN;
    private long lastFixTs = -1;

    /** Mulai menghitung 30 detik. Panggilan berikutnya tidak mengulang hitungan. */
    public void startWaiting(long nowMs) {
        if (waitingSince < 0) {
            waitingSince = nowMs;
        }
    }

    public void onFix(float accuracyM, long fixTs) {
        lastAccuracy = accuracyM;
        lastFixTs = fixTs;
    }

    public boolean isReady(long nowMs) {
        return lastFixTs >= 0
                && nowMs - lastFixTs <= MAX_FIX_AGE_MS
                && !Float.isNaN(lastAccuracy)
                && lastAccuracy <= READY_ACCURACY_M;
    }

    /** True kalau sudah menunggu 30 detik tanpa sinyal bagus. */
    public boolean canStartAnyway(long nowMs) {
        return waitingSince >= 0 && nowMs - waitingSince >= WAIT_LIMIT_MS;
    }

    /** Sisa waktu sampai Start boleh ditekan dengan peringatan, 0 kalau sudah boleh. */
    public long msUntilCanStartAnyway(long nowMs) {
        if (waitingSince < 0) {
            return WAIT_LIMIT_MS;
        }
        return Math.max(0, WAIT_LIMIT_MS - (nowMs - waitingSince));
    }

    /** Akurasi fix terakhir, NaN kalau belum ada. */
    public float getLastAccuracy() {
        return lastAccuracy;
    }
}
