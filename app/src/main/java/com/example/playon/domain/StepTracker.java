package com.example.playon.domain;

import java.util.ArrayDeque;

/**
 * Langkah dan cadence dari Step Counter. Sensor itu mengirim total langkah sejak HP dinyalakan,
 * jadi nilai pertama dipakai sebagai titik awal. Langkah saat pause tidak dihitung.
 */
public final class StepTracker {

    /** Jendela untuk menghitung cadence. */
    public static final long CADENCE_WINDOW_MS = 30_000;
    /** Cadence baru ditampilkan kalau data dalam jendela minimal sepanjang ini. */
    public static final long MIN_CADENCE_SPAN_MS = 10_000;

    private long lastTotal = -1;
    private int steps;
    /** Pasangan (waktu, langkah kumulatif) untuk cadence. */
    private final ArrayDeque<long[]> history = new ArrayDeque<>();

    /**
     * @param sensorTotal nilai mentah Step Counter (total sejak boot)
     * @param counting    false saat pause: langkah diabaikan
     */
    public void onSensorTotal(long sensorTotal, long tsMs, boolean counting) {
        if (lastTotal < 0 || sensorTotal < lastTotal) {
            // Nilai pertama, atau HP baru restart sehingga hitungan sensor kembali ke 0.
            lastTotal = sensorTotal;
            history.clear();
            history.addLast(new long[]{tsMs, steps});
            return;
        }
        long delta = sensorTotal - lastTotal;
        lastTotal = sensorTotal;
        if (!counting) {
            history.clear();   // cadence dihitung ulang setelah lanjut
            return;
        }
        steps += (int) delta;
        if (history.isEmpty()) {
            // Titik awal setelah pause: langkah sebelum event ini tidak diketahui waktunya.
            history.addLast(new long[]{tsMs, steps - delta});
        }
        history.addLast(new long[]{tsMs, steps});
        trim(tsMs);
    }

    public int getSteps() {
        return steps;
    }

    /** Langkah per menit dalam jendela terakhir, -1 kalau data belum cukup. */
    public int cadenceSpm(long nowMs) {
        trim(nowMs);
        if (history.size() < 2) {
            return -1;
        }
        long[] first = history.peekFirst();
        long[] last = history.peekLast();
        long spanMs = nowMs - first[0];
        if (spanMs < MIN_CADENCE_SPAN_MS) {
            return -1;
        }
        return (int) Math.round((last[1] - first[1]) * 60_000.0 / spanMs);
    }

    private void trim(long nowMs) {
        while (history.size() > 1 && nowMs - history.peekFirst()[0] > CADENCE_WINDOW_MS) {
            history.removeFirst();
        }
    }
}
